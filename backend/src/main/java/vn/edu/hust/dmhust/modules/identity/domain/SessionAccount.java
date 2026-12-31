package vn.edu.hust.dmhust.modules.identity.domain;

import java.util.Set;

/** What the per-request session check learns about the session's account. */
public record SessionAccount(
    String classification, boolean mustChangePassword, Set<String> roleCodes) {

  public SessionAccount {
    roleCodes = Set.copyOf(roleCodes);
  }
}
