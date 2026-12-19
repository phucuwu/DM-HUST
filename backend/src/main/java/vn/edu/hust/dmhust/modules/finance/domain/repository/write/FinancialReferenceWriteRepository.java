package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;

/** Caller-owned authorized command transaction; append only, no cached balances. */
public interface FinancialReferenceWriteRepository {
  void insert(FinancialReadReference reference);
}
