package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Evidence;

/** Review reads across all buildings after the caller authorizes an active Finance actor. */
public interface PaymentClaimReviewReadRepository {
  enum Sort {
    SUBMITTED_AT_ASC,
    SUBMITTED_AT_DESC,
    ID_ASC,
    ID_DESC
  }

  record QueueItem(
      UUID id,
      UUID invoiceId,
      UUID priorClaimId,
      UUID studentAccountId,
      Instant submittedAt,
      LocalDate reportedDate,
      BigInteger reportedAmountVnd,
      String reportedReference) {}

  record QueuePage(List<QueueItem> items, int page, int size, long totalElements, int totalPages) {
    public QueuePage {
      items = List.copyOf(items);
    }
  }

  QueuePage pending(int page, int size, Sort sort);

  Optional<Evidence> findSubmittedEvidence(UUID claimId);
}
