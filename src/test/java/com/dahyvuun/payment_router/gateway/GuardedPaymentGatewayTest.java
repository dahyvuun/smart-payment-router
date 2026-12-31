package com.dahyvuun.payment_router.gateway;

import com.dahyvuun.payment_router.domain.PaymentRoute;
import com.dahyvuun.payment_router.domain.Transaction;
import com.dahyvuun.payment_router.exception.ExternalApiException;
import com.dahyvuun.payment_router.service.FailureEmbeddingService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** DB, Redis, Kafka 없이 Circuit Breaker 프록시 동작만 검증한다. */
@SpringBootTest(classes = GuardedPaymentGateway.class, properties = {
        "resilience4j.circuitbreaker.instances.paymentGateway.sliding-window-size=5",
        "resilience4j.circuitbreaker.instances.paymentGateway.minimum-number-of-calls=3",
        "resilience4j.circuitbreaker.instances.paymentGateway.failure-rate-threshold=50"
})
@ImportAutoConfiguration({AopAutoConfiguration.class, CircuitBreakerAutoConfiguration.class})
class GuardedPaymentGatewayTest {

    @Autowired GuardedPaymentGateway guarded;
    @Autowired CircuitBreakerRegistry registry;
    @MockitoBean PaymentGateway paymentGateway;
    @MockitoBean FailureEmbeddingService failureEmbeddingService;

    private final Transaction transaction = Transaction.builder().id(1L).build();
    private final PaymentRoute route = PaymentRoute.builder().paymentMethod("CARD").build();

    @BeforeEach
    void reset() {
        registry.circuitBreaker("paymentGateway").reset();
    }

    @Test
    void success_returnsTrue() {
        assertThat(guarded.approve(transaction, route)).isTrue();
        verifyNoInteractions(failureEmbeddingService);
    }

    @Test
    void failure_runsFallbackAndStoresEmbedding() {
        doThrow(new ExternalApiException("PG", "timeout", null))
                .when(paymentGateway).approve(any(), any());

        assertThat(guarded.approve(transaction, route)).isFalse();
        verify(failureEmbeddingService).embedFailure(any(), any(), any());
    }

    @Test
    void repeatedFailures_openCircuitAndSkipGateway() {
        doThrow(new ExternalApiException("PG", "timeout", null))
                .when(paymentGateway).approve(any(), any());

        for (int i = 0; i < 4; i++) {
            guarded.approve(transaction, route);
        }

        assertThat(registry.circuitBreaker("paymentGateway").getState())
                .isEqualTo(CircuitBreaker.State.OPEN);
        verify(paymentGateway, times(3)).approve(any(), any());
    }
}
