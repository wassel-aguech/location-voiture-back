package com.gldra.reservation.security;

public record JwtUser(Long userId, String email, String fullName, String role) {
}
