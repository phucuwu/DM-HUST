package vn.edu.hust.archfixture.modules.alpha.infrastructure;

import vn.edu.hust.archfixture.modules.alpha.api.AlphaApiMarker;

/** VIOLATION (issue #15): business infrastructure depends on a module {@code api} package. */
public class InfraUsesApi {
  public Class<?> marker() {
    return AlphaApiMarker.class;
  }
}
