package com.zigzag.sizz.auth.service;

import java.time.Instant;
import java.util.Optional;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.auth.model.VerificationCode;
import com.zigzag.sizz.auth.repository.RefreshTokenRepository;
import com.zigzag.sizz.auth.repository.VerificationCodeRepository;
import com.zigzag.sizz.security.JwtProperties;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private VerificationCodeRepository verificationCodeRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private EmailService emailService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties("1234567890123456789012345678901234567890", Duration.ofMinutes(15), Duration.ofDays(7));
        when(passwordEncoder.encode(any())).thenReturn("encodedDummy");
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                verificationCodeRepository,
                passwordEncoder,
                jwtService,
                properties,
                emailService
        );
    }

    @Test
    void sendVerificationCodeSavesCodeAndSendsEmail() {
        String email = "Test@Example.Com";
        String firstName = "Maria";
        User user = new User("test@example.com", firstName, "Lopez", "encoded", Role.USER, Instant.now());

        when(userRepository.findByEmail("test@example.com")).thenReturn(Optional.of(user));

        authService.sendVerificationCode(email, firstName);

        ArgumentCaptor<VerificationCode> codeCaptor = ArgumentCaptor.forClass(VerificationCode.class);
        verify(verificationCodeRepository).save(codeCaptor.capture());

        VerificationCode savedCode = codeCaptor.getValue();
        assertThat(savedCode.getEmail()).isEqualTo("test@example.com");

        ArgumentCaptor<String> codeParamCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationCode(eq("test@example.com"), eq("Maria"), codeParamCaptor.capture());
        assertThat(codeParamCaptor.getValue()).matches("\\d{6}");
    }

    @Test
    void sendVerificationCodeThrowsWhenEmailAlreadyExists() {
        String email = "existing@example.com";
        String firstName = "Maria";
        User user = new User("existing@example.com", firstName, "Lopez", "encoded", Role.USER, Instant.now());
        user.activate();

        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.sendVerificationCode(email, firstName))
                .isInstanceOf(com.zigzag.sizz.auth.exception.EmailAlreadyExistsException.class);

        verifyNoInteractions(verificationCodeRepository);
        verifyNoInteractions(emailService);
    }
}
