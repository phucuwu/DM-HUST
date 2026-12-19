package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Appeal;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Detail;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRows.Summary;

/** Staff reads of applications and appeals (US-S2-F13-005, 008). */
public interface StaffApplicationReadRepository {

  /** Oldest submission first, then reference; {@code null} filters are ignored. */
  ReadSlice<Summary> applications(UUID intakeId, String status, long offset, int size);

  Optional<Detail> application(UUID id);

  /** Oldest filing first, then id; a {@code null} status is ignored. */
  ReadSlice<Appeal> appeals(String status, long offset, int size);

  Optional<Appeal> appeal(UUID id);
}
