package vn.edu.hust.dmhust.modules.identity.domain;

import java.util.Set;

/**
 * Google's ID tokens name their issuer in two spellings. One Google identity is one (issuer,
 * subject) pair only if both spellings mean the same issuer, so a link is stored under {@link
 * #CANONICAL} and looked up under either spelling (S2-F12 AC-S2-F12-006-01, 006-02).
 */
public final class GoogleIssuer {

  /** The spelling every new link is stored under. */
  public static final String CANONICAL = "https://accounts.google.com";

  /** Every spelling Google uses, the canonical one included. */
  public static final Set<String> SPELLINGS = Set.of(CANONICAL, "accounts.google.com");

  private GoogleIssuer() {}

  /** {@link #CANONICAL} for a Google spelling; any other issuer unchanged. */
  public static String canonical(String issuer) {
    return SPELLINGS.contains(issuer) ? CANONICAL : issuer;
  }
}
