package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Finance-owned generated attribution of rooms, room types and students over billing months, read
 * lock-free in one SQL statement in the caller's transaction. Never reads a housing table.
 */
public interface GeneratedObligationReadRepository {
  /**
   * Every issued invoice (line attribution) and every current NO_CHARGE result (retained-basis
   * attribution, fail-closed when unreadable) of the scope in months {@code [fromMonth,
   * toMonthExclusive)}; an empty end is open. Rows are sorted by month, student, source, invoice,
   * result, room and room type. Fails when the publication fence is missing.
   */
  GeneratedObligationSnapshot read(
      Set<UUID> roomIds,
      Set<UUID> roomTypeIds,
      Set<UUID> studentIds,
      LocalDate fromMonth,
      Optional<LocalDate> toMonthExclusive);
}
