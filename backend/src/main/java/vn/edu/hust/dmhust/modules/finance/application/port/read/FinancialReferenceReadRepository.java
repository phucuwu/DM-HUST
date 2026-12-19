package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;

/** Scope comes from fresh trusted authorization, never request JSON. */
public interface FinancialReferenceReadRepository {
  Optional<FinancialReadReference> find(UUID id, String authorizedContextHash);
}
