package com.gldra.agency.security;

public record JwtUser(Long userId, String email, String fullName, String role) {
}
