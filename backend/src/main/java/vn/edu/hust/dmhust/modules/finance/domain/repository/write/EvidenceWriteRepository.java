package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;

/** Insert-only private evidence within the authorized caller's existing read-write transaction. */
public interface EvidenceWriteRepository {
  void store(FinanceEvidence evidence);
}
