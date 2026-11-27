package com.gldra.auth.security;

public record JwtUser(Long userId, String email, String fullName, String role) {
}
