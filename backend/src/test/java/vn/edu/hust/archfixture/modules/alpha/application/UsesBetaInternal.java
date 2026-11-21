package vn.edu.hust.archfixture.modules.alpha.application;

import vn.edu.hust.archfixture.modules.beta.infrastructure.BetaInternal;

/** VIOLATION (AC-S1-F01-002-01): uses another module's internal package. */
public class UsesBetaInternal {
  public String call() {
    return new BetaInternal().secret();
  }
}
