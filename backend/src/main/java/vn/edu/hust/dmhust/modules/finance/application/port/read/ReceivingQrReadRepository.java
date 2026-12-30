package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.time.Instant;
import java.util.Optional;

public interface ReceivingQrReadRepository {
  record Effective(String bank, String beneficiary, String accountNumber, String qrPngBase64) {}

  Optional<Effective> effectiveAt(Instant at);
}
