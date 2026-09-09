package com.dahyvuun.payment_router.service;

import com.dahyvuun.payment_router.dto.PaymentEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentEventProducerTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private PaymentEventProducer paymentEventProducer;

    @BeforeEach
    void setUp() {
        // ObjectMapper는 실제 객체를 사용 (직렬화 로직까지 함께 검증)
        paymentEventProducer = new PaymentEventProducer(kafkaTemplate, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    @DisplayName("결제 이벤트 발행 성공 - 올바른 토픽과 키로 전송됨")
    void sendPaymentEvent_success_sendsToCorrectTopic() {
        // given
        PaymentEvent event = new PaymentEvent(
                1L, "test@test.com", new BigDecimal("100.00"),
                "USD", "BANK_TRANSFER", "COMPLETED", LocalDateTime.now()
        );

        // when
        paymentEventProducer.sendPaymentEvent(event);

        // then
        verify(kafkaTemplate).send(eq("payment-events"), eq("1"), anyString());
    }

    @Test
    @DisplayName("결제 이벤트 발행 - 메시지 본문에 거래 정보가 포함됨")
    void sendPaymentEvent_messageContainsTransactionData() {
        // given
        PaymentEvent event = new PaymentEvent(
                2L, "user2@test.com", new BigDecimal("250.50"),
                "EUR", "CARD", "COMPLETED", LocalDateTime.now()
        );

        // when
        paymentEventProducer.sendPaymentEvent(event);

        // then
        verify(kafkaTemplate).send(eq("payment-events"), eq("2"),
                org.mockito.ArgumentMatchers.contains("EUR"));
    }

    @Test
    @DisplayName("Kafka 전송 실패해도 예외를 밖으로 던지지 않음")
    void sendPaymentEvent_kafkaSendFails_doesNotThrow() {
        // given
        PaymentEvent event = new PaymentEvent(
                3L, "user3@test.com", new BigDecimal("50.00"),
                "USD", "BANK_TRANSFER", "COMPLETED", LocalDateTime.now()
        );
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("Kafka connection failed"));

        // when & then - 예외가 밖으로 안 나가야 함 (내부에서 catch)
        paymentEventProducer.sendPaymentEvent(event);
    }
}