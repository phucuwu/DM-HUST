package vn.edu.hust.dmhust.modules.finance.application.port.read;

import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceReference;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Claim;

/** Owner-filtered payment history at the same committed cut as the invoice balance. */
public interface PaymentHistoryReadRepository {
  record Adjustment(UUID id, Instant postedAt, BigInteger deltaVnd, String reason) {}

  record Posting(
      UUID id, Instant postedAt, String kind, BigInteger deltaVnd, UUID priorPostingId) {}

  record History(List<Adjustment> adjustments, List<Posting> postings, List<Claim> claims) {
    public History {
      adjustments = List.copyOf(adjustments);
      postings = List.copyOf(postings);
      claims = List.copyOf(claims);
    }
  }

  enum Effect {
    REVERSED,
    CREDITED
  }

  record InvoiceEffect(UUID invoiceId, Effect effect) {}

  List<InvoiceEffect> findOwnedEffects(UUID actionId, UUID owner);

  /** The invoice {@code adjustmentId} belongs to, when that invoice is {@code owner}'s. */
  Optional<UUID> findOwnedAdjustmentInvoice(UUID adjustmentId, UUID owner);

  History readOwn(UUID invoice, UUID owner, BalanceReference cut);
}
