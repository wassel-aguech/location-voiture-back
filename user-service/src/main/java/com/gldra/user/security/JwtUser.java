package com.gldra.user.security;

public record JwtUser(Long userId, String email, String fullName, String role) {
}
