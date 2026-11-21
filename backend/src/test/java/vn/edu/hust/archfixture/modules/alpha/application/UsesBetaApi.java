package vn.edu.hust.archfixture.modules.alpha.application;

import vn.edu.hust.archfixture.modules.beta.api.BetaApi;

/** Allowed: uses beta only through its api package. */
public class UsesBetaApi {
  public String call(BetaApi beta) {
    return beta.name();
  }
}
