package vn.edu.hust.dmhust.modules.finance.domain.repository.write;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReceivingInstructionWriteRepository {
  record Version(
      UUID id,
      UUID accountId,
      String bank,
      String beneficiary,
      String accountNumber,
      Instant effectiveFrom,
      Instant effectiveUntil,
      String reason) {}

  record Page(List<Version> items, int page, int size, long totalElements, int totalPages) {
    public Page {
      items = List.copyOf(items);
    }
  }

  enum Sort {
    EFFECTIVE_ASC,
    EFFECTIVE_DESC,
    ID_ASC,
    ID_DESC
  }

  void lockRotation();

  Optional<Version> latest();

  Version append(
      String bank,
      String beneficiary,
      String accountNumber,
      Instant effectiveFrom,
      String reason,
      UUID actor,
      Instant recordedAt);
}
