package com.app.nurseryServer.utils;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class RateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final int LOCK_TIME_MINUTES = 15;

    private final Cache<String, Integer> loginAttempts = CacheBuilder.newBuilder()
            .expireAfterWrite(LOCK_TIME_MINUTES, TimeUnit.MINUTES)
            .build();

    /**
     * Check if an email is rate limited
     * @param email User's email address
     * @return true if rate limited, false otherwise
     */
    public boolean isRateLimited(String email) {
        Integer attempts = loginAttempts.getIfPresent(email);
        return attempts != null && attempts >= MAX_ATTEMPTS;
    }

    /**
     * Record a login attempt for an email
     * @param email User's email address
     */
    public void recordAttempt(String email) {
        Integer attempts = loginAttempts.getIfPresent(email);
        if (attempts == null) {
            loginAttempts.put(email, 1);
        } else {
            loginAttempts.put(email, attempts + 1);
        }
    }

    /**
     * Clear attempts for an email (successful login)
     * @param email User's email address
     */
    public void clearAttempts(String email) {
        loginAttempts.invalidate(email);
    }

    /**
     * Get remaining attempts before lockout
     * @param email User's email address
     * @return remaining attempts
     */
    public int getRemainingAttempts(String email) {
        Integer attempts = loginAttempts.getIfPresent(email);
        if (attempts == null) {
            return MAX_ATTEMPTS;
        }
        return Math.max(0, MAX_ATTEMPTS - attempts);
    }
}
