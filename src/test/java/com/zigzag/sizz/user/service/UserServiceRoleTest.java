package com.zigzag.sizz.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.List;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.Test;

class UserServiceRoleTest {
    @Test
    void updatesAndReturnsAssignedRole() {
        var repository = mock(UserRepository.class);
        var user = new User("guide@test", "Guide", "One", "hash", Role.USER, Instant.now());
        when(repository.findById(user.getId())).thenReturn(Optional.of(user));

        var response = new UserService(repository).updateRole(user.getId(), Role.GUIDE);

        assertEquals(Role.GUIDE, response.role());
        assertEquals(Role.GUIDE, user.getRole());
    }

    @Test
    void missingUserCannotBeAssignedRole() {
        var repository = mock(UserRepository.class);
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> new UserService(repository).updateRole(id, Role.ADMIN));
    }

    @Test
    void adminUserListingContainsOnlyPublicUserResponses() {
        var repository = mock(UserRepository.class);
        var user = new User("guide@test", "Guide", "One", "secret-hash", Role.GUIDE, Instant.now());
        when(repository.findAll()).thenReturn(List.of(user));

        var result = new UserService(repository).listUsers();

        assertEquals(1, result.size());
        assertEquals(Role.GUIDE, result.getFirst().role());
        assertFalse(result.getFirst().toString().contains("secret-hash"));
    }
}
