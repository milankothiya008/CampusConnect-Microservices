package com.example.userservice.service;

import com.example.userservice.entity.User;
import com.example.userservice.exception.UnauthorizedException;
import com.example.userservice.exception.UserNotFoundException;
import com.example.userservice.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentUserService {

    private final UserRepository userRepository;

    public String getCurrentUserId() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {

            throw new UnauthorizedException(
                    "User not authenticated"
            );
        }

        return authentication.getName();
    }

    @Transactional(readOnly = true)
    public User getCurrentUser() {

        String userId = getCurrentUserId();

        return userRepository.findByIdAndDeletedFalse(userId)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found")
                );
    }
}