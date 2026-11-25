package vn.edu.hust.dmhust.modules.housing.application;

import vn.edu.hust.dmhust.modules.housing.domain.HousingError;

public final class HousingVersions {
  private HousingVersions() {}

  public static void requireVersion(long current, Long expected) {
    if (expected == null || current != expected) {
      throw HousingError.VERSION_CONFLICT.exception();
    }
  }
}
