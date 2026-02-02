package com.webtrak.auth_service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Token Blacklist Service
 * Manages blacklisted JWT tokens in memory
 * Tokens are blacklisted when users log out
 */
@Service
@Slf4j
public class TokenBlacklistService {

    // Store token -> expiration time
    // Key: JWT token (or token hash)
    // Value: Expiration timestamp (when token naturally expires)
    private final ConcurrentMap<String, Long> blacklistedTokens = new ConcurrentHashMap<>();

    /**
     * Add a token to the blacklist
     * @param token The JWT token to blacklist
     * @param expirationTime The token's expiration timestamp (in milliseconds)
     */
    public void blacklistToken(String token, Long expirationTime) {
        if (token == null || token.isEmpty()) {
            log.warn("Attempted to blacklist null or empty token");
            return;
        }

        // Store token with its expiration time
        blacklistedTokens.put(token, expirationTime);
        log.info("Token blacklisted. Blacklist size: {}", blacklistedTokens.size());
    }

    /**
     * Check if a token is blacklisted
     * @param token The JWT token to check
     * @return true if token is blacklisted, false otherwise
     */
    public boolean isTokenBlacklisted(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }

        Long expirationTime = blacklistedTokens.get(token);
        if (expirationTime == null) {
            return false;
        }

        // If token has expired naturally, remove it from blacklist
        if (System.currentTimeMillis() > expirationTime) {
            blacklistedTokens.remove(token);
            log.debug("Removed expired token from blacklist");
            return false;
        }

        return true;
    }

    /**
     * Remove a token from blacklist (if needed)
     * @param token The JWT token to remove
     */
    public void removeFromBlacklist(String token) {
        if (token != null) {
            blacklistedTokens.remove(token);
            log.debug("Token removed from blacklist");
        }
    }

    /**
     * Get current blacklist size (for monitoring)
     * @return Number of tokens in blacklist
     */
    public int getBlacklistSize() {
        return blacklistedTokens.size();
    }

    /**
     * Clean up expired tokens from blacklist
     * Runs every hour to remove naturally expired tokens
     */
    @Scheduled(fixedRate = 3600000) // Run every hour (3600000 ms)
    public void cleanupExpiredTokens() {
        long currentTime = System.currentTimeMillis();
        int initialSize = blacklistedTokens.size();

        // Remove all expired tokens
        blacklistedTokens.entrySet().removeIf(entry -> {
            boolean expired = currentTime > entry.getValue();
            if (expired) {
                log.debug("Cleaning up expired token from blacklist");
            }
            return expired;
        });

        int removed = initialSize - blacklistedTokens.size();
        if (removed > 0) {
            log.info("Cleaned up {} expired tokens from blacklist. Remaining: {}", removed, blacklistedTokens.size());
        }
    }
}

