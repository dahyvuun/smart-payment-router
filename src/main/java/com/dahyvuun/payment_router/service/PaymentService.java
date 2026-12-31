package com.dahyvuun.payment_router.service;

import com.dahyvuun.payment_router.domain.PaymentRoute;
import com.dahyvuun.payment_router.domain.Transaction;
import com.dahyvuun.payment_router.domain.Wallet;
import com.dahyvuun.payment_router.dto.PaymentEvent;
import com.dahyvuun.payment_router.dto.PaymentRequest;
import com.dahyvuun.payment_router.dto.PaymentResponse;
import com.dahyvuun.payment_router.exception.ResourceNotFoundException;
import com.dahyvuun.payment_router.gateway.GuardedPaymentGateway;
import com.dahyvuun.payment_router.repository.PaymentRouteRepository;
import com.dahyvuun.payment_router.repository.TransactionRepository;
import com.dahyvuun.payment_router.repository.UserRepository;
import com.dahyvuun.payment_router.routing.RoutingEngine;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private final RoutingEngine routingEngine;
    private final TransactionRepository transactionRepository;
    private final PaymentRouteRepository paymentRouteRepository;
    private final UserRepository userRepository;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;
    private final PaymentEventProducer paymentEventProducer;
    private final GuardedPaymentGateway paymentGateway;

    @Transactional
    public PaymentResponse processPayment(String email, PaymentRequest request, String idempotencyKey) {

        // 1. Idempotency 체크 (기존 코드 그대로)
        if (idempotencyKey != null) {
            Optional<String> cached = idempotencyService.get(idempotencyKey);
            if (cached.isPresent()) {
                log.info("Duplicate request detected, returning cached response for key: {}", idempotencyKey);
                try {
                    return objectMapper.readValue(cached.get(), PaymentResponse.class);
                } catch (Exception e) {
                    log.error("Failed to deserialize cached response", e);
                }
            }
        }

        // 2. 유저 확인 (기존 코드 그대로)
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));

        // 3. 지갑 확인 (기존 코드 그대로)
        Wallet wallet = user.getWallets().stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + email));

        // 4. 라우팅 (기존 코드 그대로)
        List<PaymentRoute> availableRoutes = routingEngine.buildAvailableRoutes();
        PaymentRoute selectedRoute = routingEngine.selectRoute(availableRoutes, request.getStrategy());

        // 5. Transaction 저장 (승인 전: PENDING)
        Transaction transaction = Transaction.builder()
                .wallet(wallet)
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .status("PENDING")
                .build();
        transaction = transactionRepository.save(transaction);

        // 6. 게이트웨이 승인 (Circuit Breaker 적용) 후 결과 반영
        boolean approved = paymentGateway.approve(transaction, selectedRoute);
        if (approved) {
            transaction.complete();
        } else {
            transaction.fail();
        }

        selectedRoute = PaymentRoute.builder()
                .transaction(transaction)
                .paymentMethod(selectedRoute.getPaymentMethod())
                .feeRate(selectedRoute.getFeeRate())
                .successRate(selectedRoute.getSuccessRate())
                .selected(approved)
                .build();
        paymentRouteRepository.save(selectedRoute);

        PaymentResponse response = new PaymentResponse(transaction, selectedRoute);

        // 7. Idempotency 저장 (기존 코드 그대로)
        if (idempotencyKey != null) {
            try {
                idempotencyService.save(idempotencyKey, objectMapper.writeValueAsString(response));
            } catch (Exception e) {
                log.error("Failed to cache idempotency response", e);
            }
        }

        // 8. Kafka 이벤트 발행 (기존 코드 그대로)
        PaymentEvent event = new PaymentEvent(
                transaction.getId(),
                email,
                transaction.getAmount(),
                transaction.getCurrency(),
                selectedRoute.getPaymentMethod(),
                transaction.getStatus(),
                transaction.getCreatedAt()
        );
        paymentEventProducer.sendPaymentEvent(event);

        log.info("Payment {}: {} {} via {}", transaction.getStatus(),
                request.getAmount(), request.getCurrency(), selectedRoute.getPaymentMethod());
        return response;
    }
}
