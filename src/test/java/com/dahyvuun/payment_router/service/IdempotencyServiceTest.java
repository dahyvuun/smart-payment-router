package com.dahyvuun.payment_router.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private IdempotencyService idempotencyService;

    @BeforeEach
    void setUp() {
        idempotencyService = new IdempotencyService(redisTemplate);
    }

    @Test
    @DisplayName("exists - 키가 존재하면 true 반환")
    void exists_keyPresent_returnsTrue() {
        // given
        when(redisTemplate.hasKey("idempotency:key1")).thenReturn(true);

        // when
        boolean result = idempotencyService.exists("key1");

        // then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("exists - 키가 없으면 false 반환")
    void exists_keyAbsent_returnsFalse() {
        // given
        when(redisTemplate.hasKey("idempotency:key2")).thenReturn(false);

        // when
        boolean result = idempotencyService.exists("key2");

        // then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("get - 값이 있으면 Optional로 반환")
    void get_valuePresent_returnsOptionalWithValue() {
        // given
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("idempotency:key3")).thenReturn("cached-response");

        // when
        Optional<String> result = idempotencyService.get("key3");

        // then
        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo("cached-response");
    }

    @Test
    @DisplayName("get - 값이 없으면 빈 Optional 반환")
    void get_valueAbsent_returnsEmptyOptional() {
        // given
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("idempotency:key4")).thenReturn(null);

        // when
        Optional<String> result = idempotencyService.get("key4");

        // then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("save - TTL과 함께 값을 저장함")
    void save_storesValueWithTtl() {
        // given
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        // when
        idempotencyService.save("key5", "response-body");

        // then
        verify(valueOperations).set(
                eq("idempotency:key5"),
                eq("response-body"),
                eq(Duration.ofHours(24))
        );
    }
}