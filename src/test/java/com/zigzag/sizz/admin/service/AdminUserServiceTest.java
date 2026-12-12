package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.admin.dto.CreateUserRequest;
import com.zigzag.sizz.user.dto.UserResponse;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private com.zigzag.sizz.auth.repository.VerificationCodeRepository verificationCodeRepository;

    @Mock
    private com.zigzag.sizz.auth.service.EmailService emailService;

    @InjectMocks
    private AdminUserService adminUserService;

    @BeforeEach
    void setUp() {
    }

    @Test
    void createUser_normalizesEmailBeforeExistsCheckAndSave() {
        CreateUserRequest request = new CreateUserRequest(
                "Ana",
                "Lopez",
                "  Ana@Example.COM  ",
                "secret123",
                Role.USER
        );

        when(userRepository.existsByEmail("ana@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encodedPassword");

        User savedMockUser = new User("ana@example.com", "Ana", "Lopez", "encodedPassword", Role.USER, Instant.now());
        when(userRepository.save(any(User.class))).thenReturn(savedMockUser);

        UserResponse response = adminUserService.createUser(request);

        assertThat(response.email()).isEqualTo("ana@example.com");

        verify(userRepository).existsByEmail("ana@example.com");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("ana@example.com");
    }

    @Test
    void createUser_rejectsWhenNormalizedEmailExists() {
        CreateUserRequest request = new CreateUserRequest(
                "Ana",
                "Lopez",
                "Ana@Example.com",
                "secret123",
                Role.USER
        );

        when(userRepository.existsByEmail("ana@example.com")).thenReturn(true);

        assertThatThrownBy(() -> adminUserService.createUser(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Ya existe un usuario con este correo electrónico");

        verify(userRepository).existsByEmail("ana@example.com");
        verify(userRepository, never()).save(any());
    }

    @Test
    void getUserById_returnsUserWhenFound() {
        java.util.UUID id = java.util.UUID.randomUUID();
        User user = new User("user@test.com", "Juan", "Perez", "hash", Role.GUIDE, Instant.now());
        when(userRepository.findById(id)).thenReturn(java.util.Optional.of(user));

        UserResponse res = adminUserService.getUserById(id);
        assertThat(res.email()).isEqualTo("user@test.com");
        assertThat(res.firstName()).isEqualTo("Juan");
        assertThat(res.role()).isEqualTo(Role.GUIDE);
    }

    @Test
    void updateUser_updatesFieldsAndReturnsUser() {
        java.util.UUID id = java.util.UUID.randomUUID();
        User user = new User("old@test.com", "Old", "Name", "hash", Role.USER, Instant.now());
        when(userRepository.findByIdForUpdate(id)).thenReturn(java.util.Optional.of(user));
        when(userRepository.existsByEmail("new@test.com")).thenReturn(false);

        com.zigzag.sizz.admin.dto.UpdateAdminUserRequest updateReq =
                new com.zigzag.sizz.admin.dto.UpdateAdminUserRequest("NewFirst", "NewLast", "new@test.com", Role.ADMIN, true);

        UserResponse res = adminUserService.updateUser(id, updateReq);
        assertThat(res.firstName()).isEqualTo("NewFirst");
        assertThat(res.lastName()).isEqualTo("NewLast");
        assertThat(res.email()).isEqualTo("new@test.com");
        assertThat(res.role()).isEqualTo(Role.ADMIN);
        assertThat(res.isActive()).isTrue();
    }
}
