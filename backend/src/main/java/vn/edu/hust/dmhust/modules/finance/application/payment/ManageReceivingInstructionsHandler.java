package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Version;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

@Service
public final class ManageReceivingInstructionsHandler {
  private static final int MAX_KEY_LENGTH = 255;

  private record Destination(
      String bank,
      String beneficiary,
      String accountNumber,
      Instant effectiveFrom,
      String reason,
      UUID expectedVersion) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final RequestWriteRepository requests;
  private final AuditRecorder audit;
  private final Clock clock;
  private final Runnable lockRotation;
  private final Supplier<Version> latest;
  private final Function<Destination, String> encodeDestination;
  private final Function<Version, String> encodeVersion;
  private final Function<String, Version> decodeVersion;
  private final AppendDestination append;

  private interface AppendDestination {
    Version apply(Destination destination, UUID actor, Instant at);
  }

  public ManageReceivingInstructionsHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      AuditRecorder audit,
      Clock clock,
      ReceivingInstructionWriteRepository writes,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    this.actors = actors;
    this.requests = requests;
    this.audit = audit;
    this.clock = clock;
    lockRotation = writes::lockRotation;
    latest = () -> writes.latest().orElse(null);
    append =
        (destination, actor, at) ->
            writes.append(
                destination.bank(),
                destination.beneficiary(),
                destination.accountNumber(),
                destination.effectiveFrom(),
                destination.reason(),
                actor,
                at);
    var writer = json.writer();
    var reader = json.readerFor(Version.class);
    encodeDestination = writer::writeValueAsString;
    encodeVersion = writer::writeValueAsString;
    decodeVersion = reader::readValue;
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  public Version rotate(
      UUID requestId,
      String bank,
      String beneficiary,
      String accountNumber,
      Instant effectiveFrom,
      String reason,
      UUID expectedCurrentVersionId) {
    return Objects.requireNonNull(
        transaction.execute(status -> {
          var actor = actors.requireMutation(Operation.FINANCE_PAYMENT_INSTRUCTIONS);
          if (requestId == null || effectiveFrom == null || effectiveFrom.getNano() % 1000 != 0)
            throw invalid("effectiveFrom");
          var input =
              new Destination(
                  indexed(bank, "bank"),
                  required(beneficiary, "beneficiary"),
                  indexed(accountNumber, "accountNumber"),
                  effectiveFrom,
                  required(reason, "reason"),
                  expectedCurrentVersionId);
          var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
          var request =
              new FinanceRequest(
                  actor,
                  "F16_RECEIVING_INSTRUCTIONS",
                  "dormitory",
                  requestId,
                  digest(encodeDestination.apply(input)),
                  now);
          var replay = claim(request);
          if (replay != null) return replay;
          lockRotation.run();
          var current = latest.get();
          if (!Objects.equals(expectedCurrentVersionId, current == null ? null : current.id())
              || effectiveFrom.isBefore(now)
              || (current != null && !effectiveFrom.isAfter(current.effectiveFrom())))
            throw DomainException.conflict(
                "RECEIVING_INSTRUCTION_CONFLICT",
                "Receiving instructions have changed or the effective time conflicts.");
          var saved = append.apply(input, actor, now);
          audit.record(
              AuditEntry.byUser(
                      actor,
                      "RECEIVING_INSTRUCTIONS_CHANGED",
                      "FINANCE_RECEIVING_INSTRUCTIONS",
                      saved.id().toString(),
                      current == null ? Map.of() : Map.of("id", current.id()),
                      Map.of("id", saved.id(), "effectiveFrom", effectiveFrom.toString()))
                  .withContext(FinanceAudit.STAFF_CONTEXT));
          requests.complete(request, encodeVersion.apply(saved));
          return saved;
        }));
  }

  private Version claim(FinanceRequest request) {
    try {
      return requests.claim(request).map(decodeVersion).orElse(null);
    } catch (InvalidDataAccessApiUsageException | IllegalArgumentException failure) {
      var cause =
          failure instanceof InvalidDataAccessApiUsageException ? failure.getCause() : failure;
      if (cause instanceof IllegalArgumentException invalid
          && "IDEMPOTENCY_CONFLICT".equals(invalid.getMessage()))
        throw DomainException.conflict(
            "IDEMPOTENCY_CONFLICT", "Request identity was used with different values.");
      throw failure;
    }
  }

  private static String required(String value, String field) {
    if (value == null || value.isBlank() || value.indexOf(0) >= 0) throw invalid(field);
    return value;
  }

  /** Bank and account number form one unique key; an unbounded value would not fit its index. */
  private static String indexed(String value, String field) {
    if (required(value, field).length() > MAX_KEY_LENGTH) throw invalid(field);
    return value;
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid receiving instruction field.")));
  }

  private static String digest(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException failure) {
      throw new IllegalStateException("SHA-256 unavailable", failure);
    }
  }
}
