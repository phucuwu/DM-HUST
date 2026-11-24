package vn.edu.hust.archfixture.modules.delta.contract;

import vn.edu.hust.archfixture.modules.gamma.contract.GammaApi;

/** VIOLATION (AC-S1-F01-002-03), with {@link GammaApi}: gamma and delta depend on each other. */
public interface DeltaApi {
  GammaApi gamma();
}
