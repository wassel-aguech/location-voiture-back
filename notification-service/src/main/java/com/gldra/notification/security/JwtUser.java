package com.gldra.notification.security;

public record JwtUser(Long userId, String email, String fullName, String role) {
}
