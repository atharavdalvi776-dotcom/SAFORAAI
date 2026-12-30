package com.safora.api.security;

/**
 * Lightweight authenticated principal extracted from a validated JWT.
 */
public record AuthenticatedUser(Long id, String email) {
}
