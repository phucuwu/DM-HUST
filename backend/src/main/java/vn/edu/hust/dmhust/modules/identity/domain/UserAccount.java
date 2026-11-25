package vn.edu.hust.dmhust.modules.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain representation of a DMS account ({@code user_account}, ERD v1 §4). Lockout counters
 * and session-related state are mutated through dedicated repository statements, never by saving
 * this snapshot.
 */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01 AC-S1-F02-006-04
public record UserAccount(
    UUID id,
    String loginEmail,
    Classification classification,
    String fullName,
    String passwordHash,
    boolean mustChangePassword,
    Instant passwordChangedAt,
    int failedLoginCount,
    Instant lockedUntil,
    boolean active,
    Instant deactivatedAt,
    Instant createdAt,
    UUID createdBy,
    Instant updatedAt,
    UUID updatedBy,
    long version) {

  public UserAccount {
    Objects.requireNonNull(id, "id");
    loginEmail = Objects.requireNonNull(loginEmail, "loginEmail").strip();
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(passwordHash, "passwordHash");
  }

  /** A self-registered student (BQ-26): no full name on the account, password not temporary. */
  public static UserAccount newStudent(UUID id, String email, String passwordHash, Instant now) {
    return new UserAccount(
        id,
        email,
        Classification.STUDENT,
        null,
        passwordHash,
        false,
        now,
        0,
        null,
        true,
        null,
        now,
        null,
        now,
        null,
        0L);
  }

  /** A staff account; {@code temporaryPassword} forces a change at first sign-in. */
  public static UserAccount newStaff(
      UUID id,
      String email,
      String fullName,
      String passwordHash,
      boolean temporaryPassword,
      Instant now,
      UUID createdBy) {
    return new UserAccount(
        id,
        email,
        Classification.STAFF,
        Objects.requireNonNull(fullName, "fullName"),
        passwordHash,
        temporaryPassword,
        now,
        0,
        null,
        true,
        null,
        now,
        createdBy,
        now,
        createdBy,
        0L);
  }

  public UserAccount withLockedUntil(Instant lockedUntil) {
    return new UserAccount(
        id,
        loginEmail,
        classification,
        fullName,
        passwordHash,
        mustChangePassword,
        passwordChangedAt,
        failedLoginCount,
        lockedUntil,
        active,
        deactivatedAt,
        createdAt,
        createdBy,
        updatedAt,
        updatedBy,
        version);
  }
}
