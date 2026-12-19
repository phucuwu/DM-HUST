package vn.edu.hust.dmhust.modules.finance.application.evidence;

import java.io.*;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;

/**
 * Bounded IO after snapshot admission, then a fresh locked authorization in the write transaction.
 */
public final class ManageEvidenceResourceHandler {
  public record Upload(
      UUID requestId, FinanceEvidence.Kind kind, String mediaType, InputStream content) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final ManageEvidenceHandler evidence;

  public ManageEvidenceResourceHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ManageEvidenceHandler evidence) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.actors = Objects.requireNonNull(actors);
    this.evidence = Objects.requireNonNull(evidence);
  }

  // TRACE: US-S2-F15-001
  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 BR-AUTH-03 BR-AUTH-04 BR-AUTH-49
  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public EvidenceRow store(Supplier<Upload> input) {
    try {
      var admitted = actors.requirePreflight(Operation.FINANCE_EVIDENCE_MANAGE);
      var value = Objects.requireNonNull(input.get());
      byte[] bytes;
      try {
        bytes = Objects.requireNonNull(value.content()).readNBytes(5242881);
      } catch (IOException failure) {
        throw new UncheckedIOException("Cannot read evidence source", failure);
      }
      if (bytes.length == 0 || bytes.length > 5242880)
        throw new IllegalArgumentException("Invalid evidence size");
      return transaction.execute(s -> {
        var actor = actors.requireMutation(Operation.FINANCE_EVIDENCE_MANAGE);
        if (!admitted.equals(actor)) throw new AccessDeniedException("Upload identity changed");
        return evidence.store(
            actor,
            value.requestId(),
            value.kind(),
            value.mediaType(),
            new ByteArrayInputStream(bytes));
      });
    } catch (InvalidDataAccessApiUsageException translated) {
      if (translated.getCause() instanceof IllegalArgumentException cause
          && "IDEMPOTENCY_CONFLICT".equals(cause.getMessage())) throw conflict();
      throw translated;
    } catch (IllegalArgumentException invalid) {
      if ("IDEMPOTENCY_CONFLICT".equals(invalid.getMessage())) throw conflict();
      throw DomainException.validation(
          List.of(new ValidationError("evidence", "INVALID", "Invalid evidence values.")));
    }
  }

  private static DomainException conflict() {
    return DomainException.conflict(
        "IDEMPOTENCY_CONFLICT", "Request identity was already used with different values.");
  }
}
