package com.dahyvuun.payment_router.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PaymentEventConsumerTest {

    private PaymentEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new PaymentEventConsumer(new ObjectMapper().findAndRegisterModules());
    }

    @Test
    @DisplayName("정상 JSON 메시지 - 예외 없이 처리됨")
    void consumePaymentEvent_validJson_doesNotThrow() {
        // given
        String validJson = """
            {
                "transactionId": 1,
                "email": "test@test.com",
                "amount": 100.00,
                "currency": "USD",
                "paymentMethod": "BANK_TRANSFER",
                "status": "COMPLETED",
                "createdAt": "2026-03-01T12:00:00"
            }
            """;

        // when & then - 예외 없이 정상 종료되어야 함
        consumer.consumePaymentEvent(validJson);
    }

    @Test
    @DisplayName("잘못된 JSON 메시지 - 예외를 밖으로 던지지 않고 내부에서 처리됨")
    void consumePaymentEvent_invalidJson_doesNotThrow() {
        // given
        String invalidJson = "{ this is not valid json }";

        // when & then - 내부에서 catch 하므로 예외가 밖으로 안 나가야 함
        consumer.consumePaymentEvent(invalidJson);
    }

    @Test
    @DisplayName("빈 문자열 메시지 - 예외를 밖으로 던지지 않음")
    void consumePaymentEvent_emptyString_doesNotThrow() {
        // given
        String emptyMessage = "";

        // when & then
        consumer.consumePaymentEvent(emptyMessage);
    }
}