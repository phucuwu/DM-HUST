package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceiptVerificationWriteRepository.Observation;

public interface ReceiptVerificationReadRepository {
  record Page(List<Observation> items, int page, int size, long totalElements, int totalPages) {
    public Page {
      items = List.copyOf(items);
    }
  }

  Page listOpen(int page, int size, String sort);

  Optional<byte[]> bankEvidence(UUID receiptId);
}
