package vn.edu.hust.dmhust.modules.finance.application.meter;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/** Internal command; the caller must hold fresh actor authorization in its write transaction. */
public final class ManageMeterHandler {
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final RequestWriteRepository requests;
  private final Consumer<Meter> insertMeter;
  private final Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageMeterHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      MeterWriteRepository meters,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    this.requests = Objects.requireNonNull(requests);
    insertMeter = Objects.requireNonNull(meters)::insert;
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Meter.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-006-05
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public Meter create(
      UUID actor,
      UUID requestId,
      Meter.Utility utility,
      String unit,
      String identifier,
      BigDecimal registerLimit) {
    // Canonicalize and reject malformed values before reserving a request identity.
    var input = Meter.create(UUID.randomUUID(), utility, unit, identifier, registerLimit);
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var request =
        new FinanceRequest(actor, "METER_CREATE_V1", "meters", requestId, digest(input), at);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException(
            "Meter creation requires an authorized caller write transaction");
      var previous = requests.claim(request);
      if (previous.isPresent()) {
        Meter original = Objects.requireNonNull(reader.readValue(previous.get()));
        if (original.utility() != input.utility()
            || !original.unit().equals(input.unit())
            || !original.identifier().equals(input.identifier())
            || !original.normalizedIdentity().equals(input.normalizedIdentity())
            || !sameLimit(original.registerLimit(), input.registerLimit()))
          throw new IllegalStateException("Invalid original meter response snapshot");
        return original;
      }
      insertMeter.accept(input);
      audit.accept(
          FinanceAudit.byFinanceStaff(
              actor,
              FinanceAudit.METER_CREATED,
              FinanceAudit.TARGET_METER,
              input.id(),
              Map.of(),
              FinanceAudit.values(
                  "utility", input.utility().name(),
                  "unit", input.unit(),
                  "identifier", input.identifier(),
                  "registerLimit", input.registerLimit()),
              null,
              null));
      requests.complete(request, writer.writeValueAsString(input));
      return input;
    });
  }

  private static boolean sameLimit(BigDecimal left, BigDecimal right) {
    return left == null ? right == null : right != null && left.compareTo(right) == 0;
  }

  private static String digest(Meter meter) {
    String payload =
        "F15-METER-CREATE:v1\n"
            + meter.utility().name()
            + "\n"
            + meter.unit()
            + "\n"
            + meter.identifier()
            + "\n"
            + meter.normalizedIdentity()
            + "\n"
            + (meter.registerLimit() == null
                ? "null"
                : meter.registerLimit().stripTrailingZeros().toPlainString());
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(payload.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }
}
