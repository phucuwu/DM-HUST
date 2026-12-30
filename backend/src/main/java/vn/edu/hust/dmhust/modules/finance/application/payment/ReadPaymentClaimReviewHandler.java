package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentClaimReviewReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentClaimReviewReadRepository.QueuePage;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PaymentClaimReviewReadRepository.Sort;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PaymentClaimWriteRepository.Evidence;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

/** Reads the Finance Pending queue and retained student evidence after fresh staff admission. */
@Service
public final class ReadPaymentClaimReviewHandler {
  private final FinanceActorGuard actors;
  private final PaymentClaimReviewReadRepository claims;

  public ReadPaymentClaimReviewHandler(
      FinanceActorGuard actors, PaymentClaimReviewReadRepository claims) {
    this.actors = actors;
    this.claims = claims;
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49 BR-S2-PAY-02
  public QueuePage pending(int page, int size, Sort order) {
    actors.requireRead(Operation.FINANCE_PAYMENT_REVIEW);
    return claims.pending(page, size, order);
  }

  // TRACE: US-S2-F16-004 AC-S2-F16-004-05 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49 BR-S2-PAY-02
  public Evidence submittedEvidence(UUID claimId) {
    actors.requireRead(Operation.FINANCE_PAYMENT_REVIEW);
    return claims
        .findSubmittedEvidence(claimId)
        .orElseThrow(
            () -> DomainException.notFound("PAYMENT_RESOURCE_NOT_FOUND", "Resource not found."));
  }
}
