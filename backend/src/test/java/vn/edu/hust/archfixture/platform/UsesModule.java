package vn.edu.hust.archfixture.platform;

import vn.edu.hust.archfixture.modules.alpha.application.UsesBetaApi;

/** VIOLATION (AC-S1-F01-002-02): platform code depends on a business module. */
public class UsesModule {
  public Object create() {
    return new UsesBetaApi();
  }
}
