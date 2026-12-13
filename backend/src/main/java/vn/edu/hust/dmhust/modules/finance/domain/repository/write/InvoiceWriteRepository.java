package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.util.Set;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;

/** After all actor/student/source guards, before any receipt/publication locks. */
public interface InvoiceWriteRepository {
  void lock(Set<InvoiceIdentity> expected);
}
