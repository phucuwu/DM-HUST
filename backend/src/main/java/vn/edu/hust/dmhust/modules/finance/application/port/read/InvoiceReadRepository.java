package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;

/** Trusted discovery before collecting earlier parent guards; caller authorizes every use. */
public interface InvoiceReadRepository {
  Optional<InvoiceIdentity> identify(UUID invoiceId);
}
