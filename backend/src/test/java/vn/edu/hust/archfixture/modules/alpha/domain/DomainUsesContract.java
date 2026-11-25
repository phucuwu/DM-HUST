package vn.edu.hust.archfixture.modules.alpha.domain;

import vn.edu.hust.archfixture.modules.alpha.contract.AlphaContractMarker;

/** VIOLATION (issue #15): domain depends on a module {@code contract} package. */
public class DomainUsesContract {
  public Class<?> contractType() {
    return AlphaContractMarker.class;
  }
}
