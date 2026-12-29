package vn.edu.hust.dmhust.modules.finance.application.evidence;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.EvidenceRow;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

/** Internal command after fresh caller authorization; no public upload or permission adapter. */
public final class ManageEvidenceHandler {
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final Consumer<FinanceEvidence> store;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageEvidenceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      EvidenceWriteRepository evidence,
      ObjectMapper json) {
    transaction = new TransactionTemplate(manager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    claim = requests::claim;
    complete = requests::complete;
    store = evidence::store;
    reader =
        json.readerFor(EvidenceRow.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02 AC-S2-F15-002-07
  public EvidenceRow store(
      UUID actor, UUID request, FinanceEvidence.Kind kind, String mediaType, InputStream content) {
    return transaction.execute(status -> {
      requireActiveWriteTransaction();
      var verified = FinanceEvidence.Content.read(Objects.requireNonNull(content));
      return storeVerified(actor, request, kind, mediaType, verified);
    });
  }

  EvidenceRow store(
      UUID actor,
      UUID request,
      FinanceEvidence.Kind kind,
      String mediaType,
      FinanceEvidence.Content content) {
    return transaction.execute(status -> {
      requireActiveWriteTransaction();
      return storeVerified(actor, request, kind, mediaType, Objects.requireNonNull(content));
    });
  }

  private static void requireActiveWriteTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Evidence upload requires an authorized caller write transaction");
  }

  private EvidenceRow storeVerified(
      UUID actor,
      UUID request,
      FinanceEvidence.Kind kind,
      String mediaType,
      FinanceEvidence.Content content) {
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var value = FinanceEvidence.create(UUID.randomUUID(), kind, mediaType, content, actor, at);
    var key =
        new FinanceRequest(actor, "EVIDENCE_STORE_V1", "evidence", request, digest(value), at);
    var saved = claim.apply(key);
    if (saved.isPresent()) {
      EvidenceRow row = Objects.requireNonNull(reader.readValue(saved.get()));
      if (row.id() == null
          || row.createdAt() == null
          || row.createdAt().getNano() % 1000 != 0
          || !actor.equals(row.actorId())
          || row.kind() != kind
          || !mediaType.equals(row.mediaType())
          || !value.sha256().equals(row.sha256())
          || value.sizeBytes() != row.sizeBytes()
          || row.retentionHeld())
        throw new IllegalStateException("Invalid original evidence response snapshot");
      return row;
    }
    store.accept(value);
    var row =
        new EvidenceRow(
            value.id(), kind, value.sha256(), value.sizeBytes(), mediaType, actor, at, false);
    complete.accept(key, writer.writeValueAsString(row));
    return row;
  }

  private static String digest(FinanceEvidence evidence) {
    // Every variable field is a closed enum/MIME, lowercase hex or decimal integer.
    String input =
        "F15-EVIDENCE:v1\n"
            + evidence.kind().name()
            + "\n"
            + evidence.mediaType()
            + "\n"
            + evidence.sha256()
            + "\n"
            + evidence.sizeBytes();
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }
}
