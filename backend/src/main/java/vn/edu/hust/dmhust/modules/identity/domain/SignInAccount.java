package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Instant;

/** Account state re-read under a share lock before a sign-in opens a session. */
public record SignInAccount(
    boolean active, Instant lockedUntil, int roleCount, String passwordHash) {}
