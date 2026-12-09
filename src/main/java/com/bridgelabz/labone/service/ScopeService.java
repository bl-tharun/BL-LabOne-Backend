package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.response.ScopeContext;

/**
 * Resolves per-request user scope and enforces scope, permission, and seniority rules (AUTH-03, AUTH-04).
 */
public interface ScopeService {

    /**
     * Resolves the current authenticated caller's scope from {@code SecurityContextHolder},
     * caching it for the duration of the active HTTP request.
     *
     * @throws org.springframework.security.authentication.BadCredentialsException if no authenticated
     *         {@link com.bridgelabz.labone.dto.response.MeResponse} principal is present
     */
    ScopeContext currentScope();

    /**
     * Resolves the caller's scope fresh from the database for the current request.
     */
    ScopeContext resolveForUser(String userId);

    /**
     * Returns true if the resolved scope includes the given capability permission key.
     */
    boolean hasPermission(ScopeContext scope, String permission);

    /**
     * Seniority check using {@code nrank}: returns true if caller is CEO or target rank is strictly lower.
     */
    boolean canActOnRank(ScopeContext scope, String targetDesignationCode);

    /**
     * Returns true if {@code targetUserId} is within the caller's resolved user visibility scope.
     */
    boolean canAccessUser(ScopeContext scope, String targetUserId);

    /**
     * Throws {@link com.bridgelabz.labone.exception.ResourceNotFoundException} (HTTP 404) if
     * {@code targetUserId} is outside the caller's scope (never 403, per AUTH-04).
     */
    void assertCanAccessUser(ScopeContext scope, String targetUserId);

    /**
     * Throws {@link com.bridgelabz.labone.exception.ResourceNotFoundException} (HTTP 404) when
     * {@code allowed} is false, masking out-of-scope resources as not found (AUTH-04).
     */
    void assertInScope(boolean allowed, String resourceName, String resourceId);
}
