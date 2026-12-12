package com.zigzag.sizz.user.service;

import com.zigzag.sizz.user.dto.UpdateUserRequest;
import com.zigzag.sizz.user.dto.UserResponse;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.List;

@Service
public class UserService {
    private UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    @Transactional(readOnly = true)
    public UserResponse getByEmail(String email){
        return userRepository.findByEmail(email)
                .map(UserResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
    }
    @Transactional(readOnly = true)
    public UserResponse getById(UUID id) {
        return userRepository.findById(id)
                .map(UserResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
    }
    @Transactional
    public UserResponse updateUser(String email, UpdateUserRequest updateUserRequest) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(()-> new IllegalArgumentException("Usuario no encontrado"));
        user.updateUser(updateUserRequest.firstName(), updateUserRequest.lastName());
        return UserResponse.fromEntity(user);
    }

    @Transactional
    public UserResponse updateRole(UUID id, Role role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        user.setRole(role);
        return UserResponse.fromEntity(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return userRepository.findAll().stream().map(UserResponse::fromEntity).toList();
    }
}
