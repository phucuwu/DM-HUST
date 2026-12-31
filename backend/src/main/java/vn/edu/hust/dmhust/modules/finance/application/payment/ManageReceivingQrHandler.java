package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingQrWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingQrWriteRepository.Destination;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;

@Service
public final class ManageReceivingQrHandler {
  public record Attachment(UUID versionId, Instant associatedAt, String mediaType) {}

  private final TransactionTemplate transaction;
  private final FinanceActorGuard actors;
  private final Function<UUID, Optional<Destination>> destinationFor;
  private final StoreQr storeQr;
  private final RequestWriteRepository requests;
  private final StaticReceivingQrValidator validator;
  private final AuditRecorder audit;
  private final Clock clock;
  private final tools.jackson.databind.ObjectReader reader;
  private final tools.jackson.databind.ObjectWriter writer;

  private interface StoreQr {
    boolean insert(UUID versionId, byte[] png, UUID actor, Instant at);
  }

  public ManageReceivingQrHandler(
      PlatformTransactionManager manager,
      FinanceActorGuard actors,
      ReceivingQrWriteRepository qr,
      RequestWriteRepository requests,
      StaticReceivingQrValidator validator,
      AuditRecorder audit,
      Clock clock,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    this.actors = actors;
    destinationFor = qr::destination;
    storeQr = qr::insert;
    this.requests = requests;
    this.validator = validator;
    this.audit = audit;
    this.clock = clock;
    reader = json.readerFor(Attachment.class);
    writer = json.writer();
  }

  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 BR-S2-PAY-02
  public Attachment attach(UUID versionId, UUID requestId, String mediaType, byte[] bytes) {
    var admitted = actors.requirePreflight(Operation.FINANCE_PAYMENT_INSTRUCTIONS);
    if (requestId == null) throw DomainException.validation(List.of());
    var destination =
        destinationFor
            .apply(versionId)
            .orElseThrow(() ->
                DomainException.notFound(
                    "RECEIVING_INSTRUCTION_NOT_FOUND", "Receiving instruction not found."));
    byte[] png =
        validator.validate(
            mediaType,
            bytes,
            destination.bank(),
            destination.accountNumber(),
            destination.beneficiary());
    String identity =
        digest(writer.writeValueAsBytes(List.of(versionId, mediaType, digest(bytes))));
    try {
      return Objects.requireNonNull(
          transaction.execute(status -> {
            var actor = actors.requireMutation(Operation.FINANCE_PAYMENT_INSTRUCTIONS);
            if (!actor.equals(admitted))
              throw DomainException.forbidden("FORBIDDEN", "Current Finance permission required.");
            var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
            var request =
                new FinanceRequest(
                    actor, "F16_ATTACH_RECEIVING_QR", "dormitory", requestId, identity, at);
            var replay = requests.claim(request);
            if (replay.isPresent()) return reader.readValue(replay.get());
            if (!storeQr.insert(versionId, png, actor, at))
              throw DomainException.conflict(
                  "RECEIVING_QR_CONFLICT", "A QR is already associated with this version.");
            audit.record(
                AuditEntry.byUser(
                        actor,
                        "RECEIVING_QR_ATTACHED",
                        "FINANCE_RECEIVING_INSTRUCTIONS",
                        versionId.toString(),
                        Map.of(),
                        Map.of("versionId", versionId))
                    .withContext(FinanceAudit.STAFF_CONTEXT));
            var saved = new Attachment(versionId, at, "image/png");
            requests.complete(request, writer.writeValueAsString(saved));
            return saved;
          }));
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

  private static String digest(byte[] input) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
    } catch (NoSuchAlgorithmException failure) {
      throw new IllegalStateException("SHA-256 unavailable", failure);
    }
  }
}
