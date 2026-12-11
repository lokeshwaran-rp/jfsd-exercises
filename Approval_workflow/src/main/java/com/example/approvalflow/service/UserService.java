package com.example.approvalflow.service;

import com.example.approvalflow.dto.CreateUserDto;
import com.example.approvalflow.dto.UserResponseDto;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ConflictException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UserResponseDto> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toDto)
                .toList();
    }

    public UserResponseDto getUserById(String id) {
        return toDto(findUserOrThrow(id));
    }

    public UserResponseDto createUser(CreateUserDto dto) {
        String normalizedEmail = dto.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email already registered: " + normalizedEmail);
        }
        String hash = passwordEncoder.encode(dto.password());
        User user = new User(dto.name().trim(), normalizedEmail, hash, dto.role(), true);
        return toDto(userRepository.save(user));
    }

    public UserResponseDto updateActive(String id, boolean active) {
        User user = findUserOrThrow(id);
        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        user.setVersion(user.getVersion() + 1);
        return toDto(userRepository.save(user));
    }

    public User findUserOrThrow(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    public User findActiveUserOrThrow(String id, String roleLabel) {
        User user = findUserOrThrow(id);
        if (!user.isActive()) {
            throw new BadRequestException(roleLabel + " is inactive");
        }
        return user;
    }

    public UserResponseDto toDto(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getActiveRequestCount()
        );
    }
}
