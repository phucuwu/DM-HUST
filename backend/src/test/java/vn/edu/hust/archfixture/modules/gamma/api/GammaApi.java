package vn.edu.hust.archfixture.modules.gamma.api;

import vn.edu.hust.archfixture.modules.delta.api.DeltaApi;

/** VIOLATION (AC-S1-F01-002-03), with {@link DeltaApi}: gamma and delta depend on each other. */
public interface GammaApi {
  DeltaApi delta();
}
