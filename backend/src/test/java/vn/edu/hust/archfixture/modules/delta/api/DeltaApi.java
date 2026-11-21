package vn.edu.hust.archfixture.modules.delta.api;

import vn.edu.hust.archfixture.modules.gamma.api.GammaApi;

/** VIOLATION (AC-S1-F01-002-03), with {@link GammaApi}: gamma and delta depend on each other. */
public interface DeltaApi {
  GammaApi gamma();
}
