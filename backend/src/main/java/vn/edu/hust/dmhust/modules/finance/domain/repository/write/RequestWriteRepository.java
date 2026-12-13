package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.util.Optional;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;

/** Caller transaction, after early authorization locks and before later Finance resource guards. */
public interface RequestWriteRepository {
  /** Empty means this attempt owns the claim; present is the original completed server response. */
  Optional<String> claim(FinanceRequest request);

  /** Complete the claimed request in the same transaction as the actual effect. */
  void complete(FinanceRequest request, String responseJson);
}
