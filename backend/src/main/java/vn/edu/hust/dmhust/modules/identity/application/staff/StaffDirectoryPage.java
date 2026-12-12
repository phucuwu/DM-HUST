package vn.edu.hust.dmhust.modules.identity.application.staff;

import java.util.List;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryRow;

/** One page of the staff directory (AC-S2-F12-007-01). */
public record StaffDirectoryPage(List<StaffDirectoryRow> items, int page, int size, long total) {

  public StaffDirectoryPage {
    items = List.copyOf(items);
  }
}
