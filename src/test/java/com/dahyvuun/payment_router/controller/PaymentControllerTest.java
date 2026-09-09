package com.dahyvuun.payment_router.controller;

import com.dahyvuun.payment_router.TestcontainersConfig;
import com.dahyvuun.payment_router.domain.User;
import com.dahyvuun.payment_router.domain.Wallet;
import com.dahyvuun.payment_router.dto.PaymentRequest;
import com.dahyvuun.payment_router.repository.UserRepository;
import com.dahyvuun.payment_router.repository.WalletRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

@SpringBootTest
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EntityManager entityManager;

    private String testEmail;

    @BeforeEach
    void setUp() {
        testEmail = "controller-test@test.com";

        User user = User.builder()
                .email(testEmail)
                .password(passwordEncoder.encode("password123"))
                .build();
        User savedUser = userRepository.save(user);

        Wallet wallet = Wallet.builder()
                .user(savedUser)
                .currency("USD")
                .balance(new BigDecimal("1000.00"))
                .build();
        walletRepository.save(wallet);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("결제 요청 성공 - 200 OK와 PaymentResponse 반환")
    @WithMockUser(username = "controller-test@test.com")
    void processPayment_success() throws Exception {
        PaymentRequest request = buildPaymentRequest("100.00", "USD", "LOWEST_FEE");

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("금액이 음수면 400 Bad Request")
    @WithMockUser(username = "controller-test@test.com")
    void processPayment_negativeAmount_returnsBadRequest() throws Exception {
        PaymentRequest request = buildPaymentRequest("-10.00", "USD", "LOWEST_FEE");

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("통화(currency)가 비어있으면 400 Bad Request")
    @WithMockUser(username = "controller-test@test.com")
    void processPayment_blankCurrency_returnsBadRequest() throws Exception {
        PaymentRequest request = buildPaymentRequest("100.00", "", "LOWEST_FEE");

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("인증 없이 요청하면 401 또는 403")
    void processPayment_unauthenticated_returnsUnauthorized() throws Exception {
        PaymentRequest request = buildPaymentRequest("100.00", "USD", "LOWEST_FEE");

        mockMvc.perform(post("/api/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())  // ← 실제 응답 전체 출력
                .andExpect(status().is4xxClientError());
    }

    // --- Helpers ---

    private PaymentRequest buildPaymentRequest(String amount, String currency, String strategy) {
        PaymentRequest req = new PaymentRequest();
        setField(req, "amount", new BigDecimal(amount));
        setField(req, "currency", currency);
        setField(req, "strategy", strategy);
        return req;
    }

    private void setField(Object obj, String fieldName, Object value) {
        try {
            var field = obj.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(obj, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}