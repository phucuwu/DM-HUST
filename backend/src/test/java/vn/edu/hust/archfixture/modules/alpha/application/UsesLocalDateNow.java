package vn.edu.hust.archfixture.modules.alpha.application;

import java.time.LocalDate;

/** VIOLATION (issue #15): nondeterministic {@code LocalDate.now()} in a business module. */
public class UsesLocalDateNow {
  public LocalDate today() {
    return LocalDate.now();
  }
}
