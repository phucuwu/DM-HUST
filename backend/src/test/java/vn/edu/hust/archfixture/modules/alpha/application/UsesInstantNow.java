package vn.edu.hust.archfixture.modules.alpha.application;

import java.time.Instant;

/** VIOLATION (issue #15): nondeterministic {@code Instant.now()} in a business module. */
public class UsesInstantNow {
  public Instant now() {
    return Instant.now();
  }
}
