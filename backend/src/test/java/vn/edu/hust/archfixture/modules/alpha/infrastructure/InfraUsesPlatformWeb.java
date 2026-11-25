package vn.edu.hust.archfixture.modules.alpha.infrastructure;

import vn.edu.hust.archfixture.platform.web.WebMarker;

/** VIOLATION (issue #15): business infrastructure depends on {@code platform.web}. */
public class InfraUsesPlatformWeb {
  public WebMarker marker() {
    return new WebMarker();
  }
}
