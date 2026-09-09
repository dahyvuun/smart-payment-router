package com.dahyvuun.payment_router.service;

import com.dahyvuun.payment_router.config.RateLimitConfig;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private RateLimitConfig rateLimitConfig;

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService(rateLimitConfig);
    }

    // 용량 2짜리 테스트 전용 버킷 (리필 없음 - 테스트 중 리필로 흔들리지 않게)
    private Bucket smallBucket(int capacity) {
        return Bucket.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillIntervally(capacity, Duration.ofMinutes(10))
                        .build())
                .build();
    }

    @Test
    @DisplayName("PAYMENT 타입 - 한도 내 요청은 허용됨")
    void checkRateLimit_payment_allowed() {
        // given
        Bucket bucket = smallBucket(2);
        when(rateLimitConfig.getPaymentBucket("user1")).thenReturn(bucket);

        // when
        RateLimitService.RateLimitResult result =
                rateLimitService.checkRateLimit("user1", RateLimitService.LimitType.PAYMENT);

        // then
        assertThat(result.allowed()).isTrue();
        assertThat(result.remainingTokens()).isEqualTo(1);
    }

    @Test
    @DisplayName("PAYMENT 타입 - 한도 초과하면 거부됨")
    void checkRateLimit_payment_exceeded_returnsDenied() {
        // given
        Bucket bucket = smallBucket(1);
        when(rateLimitConfig.getPaymentBucket("user2")).thenReturn(bucket);

        // when - 용량 1인 버킷을 두 번 연속 소비
        rateLimitService.checkRateLimit("user2", RateLimitService.LimitType.PAYMENT);
        RateLimitService.RateLimitResult second =
                rateLimitService.checkRateLimit("user2", RateLimitService.LimitType.PAYMENT);

        // then
        assertThat(second.allowed()).isFalse();
        assertThat(second.remainingTokens()).isEqualTo(0);
    }

    @Test
    @DisplayName("EXCHANGE_RATE 타입 - 올바른 버킷을 사용함")
    void checkRateLimit_exchangeRate_usesCorrectBucket() {
        // given
        Bucket bucket = smallBucket(3);
        when(rateLimitConfig.getExchangeRateBucket("user3")).thenReturn(bucket);

        // when
        RateLimitService.RateLimitResult result =
                rateLimitService.checkRateLimit("user3", RateLimitService.LimitType.EXCHANGE_RATE);

        // then
        assertThat(result.allowed()).isTrue();
        assertThat(result.remainingTokens()).isEqualTo(2);
    }

    @Test
    @DisplayName("DEFAULT 타입 - 올바른 버킷을 사용함")
    void checkRateLimit_default_usesCorrectBucket() {
        // given
        Bucket bucket = smallBucket(5);
        when(rateLimitConfig.getDefaultBucket("user4")).thenReturn(bucket);

        // when
        RateLimitService.RateLimitResult result =
                rateLimitService.checkRateLimit("user4", RateLimitService.LimitType.DEFAULT);

        // then
        assertThat(result.allowed()).isTrue();
        assertThat(result.remainingTokens()).isEqualTo(4);
    }

    @Test
    @DisplayName("waitSeconds() - 나노초를 초 단위로 정확히 변환")
    void rateLimitResult_waitSeconds_convertsCorrectly() {
        // given
        RateLimitService.RateLimitResult result =
                new RateLimitService.RateLimitResult(false, 0, 5_000_000_000L);

        // when & then
        assertThat(result.waitSeconds()).isEqualTo(5);
    }
}