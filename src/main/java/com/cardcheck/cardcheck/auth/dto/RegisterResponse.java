package com.cardcheck.cardcheck.auth.dto;

import com.cardcheck.cardcheck.user.entity.User;

/**
 * 회원가입 응답 DTO.
 */
public record RegisterResponse(
        Long id,
        String email,
        String name
) {
    public static RegisterResponse from(User user) {
        return new RegisterResponse(user.getId(), user.getEmail(), user.getName());
    }
}
