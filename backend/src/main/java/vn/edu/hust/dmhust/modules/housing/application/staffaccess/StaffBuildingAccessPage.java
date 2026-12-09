package vn.edu.hust.dmhust.modules.housing.application.staffaccess;

import java.util.List;

/** One page of the Accommodation Staff selector (AC-S2-F12-008-01). */
public record StaffBuildingAccessPage(List<StaffBuildingHolder> items, long total) {

  public StaffBuildingAccessPage {
    items = List.copyOf(items);
  }
}
