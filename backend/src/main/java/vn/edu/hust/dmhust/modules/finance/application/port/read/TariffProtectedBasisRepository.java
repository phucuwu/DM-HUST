package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.LocalDate;

/** Finance-owned conservative check for any recorded result at or after a future tariff month. */
public interface TariffProtectedBasisRepository {
  boolean hasRecordedResultFrom(LocalDate effectiveMonth);
}
