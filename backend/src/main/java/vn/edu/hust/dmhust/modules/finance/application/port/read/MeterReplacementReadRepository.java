package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy.Assignment;

/** Complete C-owned assignment scope and finalized charge protection, read under meter guards. */
public interface MeterReplacementReadRepository {
  List<Assignment> remaining(UUID roomId, Set<UUID> meters, UUID excludedAssignment);

  boolean hasProtectedBasis(
      UUID roomId, Meter.Utility utility, LocalDate fromMonth, LocalDate untilMonthExclusive);
}
