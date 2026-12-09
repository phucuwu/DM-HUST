package vn.edu.hust.dmhust.modules.identity.domain;

/**
 * Account state read under {@code user_account FOR UPDATE} by the recovery flows (S2-F12 slice S5).
 * {@code mustChangePassword} is true while a temporary password is pending.
 */
public record RecoveryAccount(boolean active, boolean mustChangePassword, String loginEmail) {}
