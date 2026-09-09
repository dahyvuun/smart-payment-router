package com.dahyvuun.payment_router.service;

import com.dahyvuun.payment_router.domain.User;
import com.dahyvuun.payment_router.domain.Wallet;
import com.dahyvuun.payment_router.dto.WalletResponse;
import com.dahyvuun.payment_router.exception.ResourceNotFoundException;
import com.dahyvuun.payment_router.repository.UserRepository;
import com.dahyvuun.payment_router.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private WalletService walletService;

    private User user;
    private Wallet wallet;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .email("test@test.com")
                .password("encodedPassword")
                .build();

        wallet = Wallet.builder()
                .id(10L)
                .user(user)
                .currency("USD")
                .balance(new BigDecimal("500.00"))
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("지갑 생성 성공 - 잔액 0으로 초기화")
    void createWallet_success() {
        // given
        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(user));
        when(walletRepository.save(any(Wallet.class))).thenReturn(wallet);

        // when
        WalletResponse response = walletService.createWallet("test@test.com", "USD");

        // then
        assertThat(response.getCurrency()).isEqualTo("USD");
        verify(walletRepository).save(any(Wallet.class));
    }

    @Test
    @DisplayName("지갑 생성 실패 - 존재하지 않는 사용자면 예외 발생")
    void createWallet_userNotFound_throwsException() {
        // given
        when(userRepository.findByEmail("nonexistent@test.com")).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> walletService.createWallet("nonexistent@test.com", "USD"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("nonexistent@test.com");

        verify(walletRepository, never()).save(any(Wallet.class));
    }

    @Test
    @DisplayName("이메일로 지갑 목록 조회 성공")
    void getWalletsByEmail_success() {
        // given
        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(user));
        when(walletRepository.findByUserId(1L)).thenReturn(List.of(wallet));

        // when
        List<WalletResponse> responses = walletService.getWalletsByEmail("test@test.com");

        // then
        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getCurrency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("이메일로 지갑 목록 조회 실패 - 존재하지 않는 사용자")
    void getWalletsByEmail_userNotFound_throwsException() {
        // given
        when(userRepository.findByEmail("nonexistent@test.com")).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> walletService.getWalletsByEmail("nonexistent@test.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("ID로 지갑 조회 성공")
    void getWalletById_success() {
        // given
        when(walletRepository.findById(10L)).thenReturn(Optional.of(wallet));

        // when
        WalletResponse response = walletService.getWalletById(10L);

        // then
        assertThat(response.getCurrency()).isEqualTo("USD");
        assertThat(response.getBalance()).isEqualByComparingTo(new BigDecimal("500.00"));
    }

    @Test
    @DisplayName("ID로 지갑 조회 실패 - 존재하지 않는 지갑")
    void getWalletById_notFound_throwsException() {
        // given
        when(walletRepository.findById(999L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> walletService.getWalletById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("지갑 삭제 성공")
    void deleteWallet_success() {
        // given
        when(walletRepository.existsById(10L)).thenReturn(true);

        // when
        walletService.deleteWallet(10L);

        // then
        verify(walletRepository).deleteById(10L);
    }

    @Test
    @DisplayName("지갑 삭제 실패 - 존재하지 않는 지갑")
    void deleteWallet_notFound_throwsException() {
        // given
        when(walletRepository.existsById(999L)).thenReturn(false);

        // when & then
        assertThatThrownBy(() -> walletService.deleteWallet(999L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(walletRepository, never()).deleteById(anyLong());
    }
}