package vn.edu.hust.dmhust.modules.identity.application.account;

import java.time.Instant;

/**
 * A temporary password issued by an administrator reset, shown once, with the instant it stops
 * working (S2-F12 AC-S2-F12-001-04, 003-02).
 */
public record TemporaryPasswordResult(String temporaryPassword, Instant expiresAt) {}
