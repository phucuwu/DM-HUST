package vn.edu.hust.dmhust.modules.housing.application;

import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.HousingRuleException;

public final class HousingVersions {
  private HousingVersions() {}

  public static void requireVersion(long current, Long expected) {
    if (expected == null || current != expected) {
      throw new HousingRuleException(HousingError.VERSION_CONFLICT);
    }
  }
}
