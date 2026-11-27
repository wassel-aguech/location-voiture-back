package com.gldra.vehicle.security;

public record JwtUser(Long userId, String email, String fullName, String role) {
}
