package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import vn.edu.hust.dmhust.modules.finance.domain.ReadingImportAcceptance;

/** Store the complete actual acceptance map in the canonical-row/parent acceptance transaction. */
public interface ImportAcceptanceWriteRepository {
  void store(ReadingImportAcceptance acceptance);
}
