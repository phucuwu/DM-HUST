package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.Optional;
import java.util.UUID;

/** Staff reads of applications and appeals (US-S2-F13-005, 008). */
public interface StaffApplicationReadRepository {

  /** Oldest submission first, then reference; {@code null} filters are ignored. */
  ReadSlice<ApplicationSummaryRow> applications(
      UUID intakeId, String status, long offset, int size);

  Optional<StaffApplicationRow> application(UUID id);

  /** Oldest filing first, then id; a {@code null} status is ignored. */
  ReadSlice<AppealRow> appeals(String status, long offset, int size);

  Optional<AppealRow> appeal(UUID id);
}
