package com.dahyvuun.payment_router.gateway;

import com.dahyvuun.payment_router.domain.PaymentRoute;
import com.dahyvuun.payment_router.domain.Transaction;
import com.dahyvuun.payment_router.service.FailureEmbeddingService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Circuit Breaker는 Spring 프록시를 거쳐야 적용되므로,
 * PaymentService와 분리된 빈에 둔다. (같은 클래스 내부 호출에는 적용되지 않음)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GuardedPaymentGateway {

    private final PaymentGateway paymentGateway;
    private final FailureEmbeddingService failureEmbeddingService;

    @CircuitBreaker(name = "paymentGateway", fallbackMethod = "approveFallback")
    public boolean approve(Transaction transaction, PaymentRoute route) {
        paymentGateway.approve(transaction, route);
        return true;
    }

    // 게이트웨이 호출 실패와 Circuit OPEN 모두 여기로 온다.
    private boolean approveFallback(Transaction transaction, PaymentRoute route, Throwable ex) {
        log.error("Payment gateway call failed: {}", ex.getMessage());
        failureEmbeddingService.embedFailure(transaction, route.getPaymentMethod(), ex.getMessage());
        return false;
    }
}
