package com.dahyvuun.payment_router.service;

import com.dahyvuun.payment_router.domain.User;
import com.dahyvuun.payment_router.dto.AuthRequest;
import com.dahyvuun.payment_router.dto.AuthResponse;
import com.dahyvuun.payment_router.exception.DuplicateEmailException;
import com.dahyvuun.payment_router.repository.UserRepository;
import com.dahyvuun.payment_router.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    private AuthRequest request;

    @BeforeEach
    void setUp() {
        request = new AuthRequest();
        setField(request, "email", "test@test.com");
        setField(request, "password", "password123");
    }

    @Test
    @DisplayName("회원가입 성공 - 새 사용자 저장 후 토큰 반환")
    void register_success() {
        // given
        when(userRepository.existsByEmail("test@test.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encodedPassword");
        when(jwtUtil.generateToken("test@test.com")).thenReturn("fake-jwt-token");

        // when
        AuthResponse response = authService.register(request);

        // then
        assertThat(response.getToken()).isEqualTo("fake-jwt-token");
        assertThat(response.getEmail()).isEqualTo("test@test.com");
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("회원가입 실패 - 이메일 중복이면 예외 발생")
    void register_duplicateEmail_throwsException() {
        // given
        when(userRepository.existsByEmail("test@test.com")).thenReturn(true);

        // when & then
        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("test@test.com");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("로그인 성공 - 인증 후 토큰 반환")
    void login_success() {
        // given
        when(jwtUtil.generateToken("test@test.com")).thenReturn("fake-jwt-token");

        // when
        AuthResponse response = authService.login(request);

        // then
        assertThat(response.getToken()).isEqualTo("fake-jwt-token");
        assertThat(response.getEmail()).isEqualTo("test@test.com");
        verify(authenticationManager).authenticate(any());
    }

    @Test
    @DisplayName("로그인 실패 - 인증 실패 시 예외 전파")
    void login_authenticationFails_throwsException() {
        // given
        doThrow(new org.springframework.security.authentication.BadCredentialsException("Bad credentials"))
                .when(authenticationManager).authenticate(any());

        // when & then
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class);
    }

    // --- Helper ---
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