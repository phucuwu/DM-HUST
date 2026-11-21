package vn.edu.hust.dmhust.modules.identity.domain;

import java.util.regex.Pattern;

/**
 * The sign-in email of an account (BR-AUTH-141, 143; DEC BQ-31). It is compared trimmed and
 * case-insensitively, as the unique index {@code ux_user_account_login_email} is; any domain is
 * accepted. The format check is deliberately plain: one {@code @}, no spaces, a dot in the domain.
 * Ownership of the mailbox is not proved in Sprint 1 (AC-S1-F02-010-10, deferred).
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-05 AC-S1-F02-010-06
public final class LoginEmail {

  public static final int MAX_LENGTH = 254;
  private static final Pattern FORMAT = Pattern.compile("[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+");

  private LoginEmail() {}

  /** {@code raw} without surrounding white space; {@code null} stays {@code null}. */
  public static String trimmed(String raw) {
    return raw == null ? null : raw.strip();
  }

  /** Whether a trimmed email has the accepted shape and length. */
  public static boolean isWellFormed(String trimmed) {
    return trimmed != null && trimmed.length() <= MAX_LENGTH && FORMAT.matcher(trimmed).matches();
  }
}
