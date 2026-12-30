package vn.edu.hust.dmhust.modules.finance.application.metering;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import org.springframework.dao.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageCorrectionEffectHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler;
import vn.edu.hust.dmhust.modules.finance.application.input.FinanceJsonBody;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * HTTP entry of {@code POST /api/finance/readings/{readingId}/corrections}: one guarded write
 * transaction (record 29 R-7) of request identity and replay, server admission of the affected
 * result scope, the immutable source correction of {@link ManageReadingCorrectionHandler} and the
 * financial effect of {@link ManageCorrectionEffectHandler}. Nothing in the request is a charge, a
 * scope or a completeness claim; all of them are derived by the server.
 *
 * <p>The affected scope is admitted conservatively before the student guards are taken (touched
 * rooms and months of the actual source, every issued invoice with a line of the utility there and
 * every current PREVIEW/NO_CHARGE result in the month window). The command then rechecks it under
 * the guards; a change in between is a {@code CONCURRENT_RETRY} refusal, never a partial effect.
 */
public final class ManageReadingCorrectionResourceHandler {
  public static final String OPERATION = "READING_CORRECTION_HTTP_V1";
  private static final ZoneId VIETNAM = BusinessCalendar.defaultZone();

  public record Correct(
      UUID readingId,
      UUID requestId,
      UUID sourceCorrectionId,
      long expectedRevision,
      BigDecimal registerValue,
      Instant observedAt,
      String unit,
      UUID evidenceReference,
      String reason,
      UUID rolloverEvidenceReference) {
    public Correct {
      Objects.requireNonNull(readingId);
      Objects.requireNonNull(requestId);
      Objects.requireNonNull(sourceCorrectionId);
      Objects.requireNonNull(registerValue);
      Objects.requireNonNull(observedAt);
      Objects.requireNonNull(unit);
      Objects.requireNonNull(evidenceReference);
      Objects.requireNonNull(reason);
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final FinanceActorGuard actors;
  private final RequestWriteRepository requests;
  private final ReadingReadRepository readings;
  private final ReadingDirectoryReadRepository directory;
  private final ReadReadingCorrectionSourceHandler sources;
  private final ReadCorrectionResultScopeHandler scopes;
  private final ManageReadingCorrectionHandler command;
  private final ManageCorrectionEffectHandler effects;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageReadingCorrectionResourceHandler(
      PlatformTransactionManager manager,
      Clock clock,
      FinanceActorGuard actors,
      RequestWriteRepository requests,
      ReadingReadRepository readings,
      ReadingDirectoryReadRepository directory,
      ReadReadingCorrectionSourceHandler sources,
      ReadCorrectionResultScopeHandler scopes,
      ManageReadingCorrectionHandler command,
      ManageCorrectionEffectHandler effects,
      ObjectMapper json) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    this.clock = Objects.requireNonNull(clock);
    this.actors = Objects.requireNonNull(actors);
    this.requests = Objects.requireNonNull(requests);
    this.readings = Objects.requireNonNull(readings);
    this.directory = Objects.requireNonNull(directory);
    this.sources = Objects.requireNonNull(sources);
    this.scopes = Objects.requireNonNull(scopes);
    this.command = Objects.requireNonNull(command);
    this.effects = Objects.requireNonNull(effects);
    reader =
        Objects.requireNonNull(json)
            .readerFor(ReadingDirectoryReadRepository.Revision.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: AC-S2-F15-001-01 AC-S2-F15-001-03 AC-S2-F15-002-06 BR-AUTH-03 BR-AUTH-04
  // TRACE: AC-S2-F15-002-08 AC-S2-F15-007-02
  public ReadingDirectoryReadRepository.Revision correctStream(
      FinanceJsonBody.Body body, Function<String, Correct> parser) {
    var admitted = actors.requirePreflight(Operation.FINANCE_READING_MANAGE);
    var text = FinanceJsonBody.read(body);
    try {
      return transaction.execute(status -> {
        var actor = actors.requireMutation(Operation.FINANCE_READING_MANAGE);
        if (!admitted.equals(actor))
          throw new AccessDeniedException("Reading correction actor changed during IO");
        var value = Objects.requireNonNull(parser.apply(text));
        var key =
            new FinanceRequest(
                actor,
                OPERATION,
                value.readingId().toString(),
                value.requestId(),
                digest(value),
                clock.instant().truncatedTo(ChronoUnit.MICROS));
        var replay = requests.claim(key);
        if (replay.isPresent()) {
          ReadingDirectoryReadRepository.Revision original =
              Objects.requireNonNull(reader.readValue(replay.get()));
          if (!original.readingId().equals(value.readingId()))
            throw new IllegalStateException("Invalid original reading correction response");
          return original;
        }
        var current = readings.find(value.readingId()).orElseThrow(NoSuchElementException::new);
        if (!current.unit().equals(value.unit())) throw invalid("unit");
        if (current.revision().revision() != value.expectedRevision())
          throw conflict("REVISION_CONFLICT", "The reading has a newer revision.");
        var replacement =
            new ReadingBatchPolicy.SourceRow(
                new MeterReadingPolicy.Reading(
                    current.meterId(), value.observedAt(), value.registerValue(), current.unit()),
                value.evidenceReference());
        // Unguarded derivation of the affected scope; the command rechecks it under the guards.
        var source =
            sources.read(
                value.readingId(),
                value.expectedRevision(),
                replacement,
                value.rolloverEvidenceReference());
        if (!source.intervals().ready() || source.touchedRooms().isEmpty())
          throw conflict("CORRECTION_CONFLICT", "The corrected reading is not a valid source.");
        LocalDate from = null, last = null;
        for (var dependency : source.dependencies()) {
          var first = month(dependency.from());
          var end = dependency.point() ? first : month(dependency.to().minus(1, ChronoUnit.MICROS));
          if (from == null || first.isBefore(from)) from = first;
          if (last == null || end.isAfter(last)) last = end;
        }
        if (from == null)
          throw conflict("CORRECTION_CONFLICT", "The corrected reading is not a valid source.");
        var scope =
            scopes.admitConservatively(
                source.touchedRooms(), source.utility(), from, last.plusMonths(1));
        var token = scopes.discover(scope).token();
        var outcome =
            command.correct(
                new ManageReadingCorrectionHandler.Command(
                    actor,
                    value.requestId(),
                    value.readingId(),
                    value.expectedRevision(),
                    value.observedAt(),
                    value.registerValue(),
                    value.evidenceReference(),
                    value.reason(),
                    scope,
                    token,
                    value.rolloverEvidenceReference(),
                    value.sourceCorrectionId()),
                facts ->
                    effects.apply(
                        actor, value.requestId(), value.reason(), facts.origin(), facts.scope()));
        var page =
            directory
                .history(value.readingId(), Math.toIntExact(outcome.correctedRevision() - 1), 1)
                .orElseThrow(() -> new IllegalStateException("Corrected reading disappeared"));
        if (page.items().size() != 1
            || page.items().getFirst().revision() != outcome.correctedRevision()
            || !value.sourceCorrectionId().equals(page.items().getFirst().sourceCorrectionId()))
          throw new IllegalStateException("Corrected reading revision is not readable");
        var response = page.items().getFirst();
        requests.complete(key, writer.writeValueAsString(response));
        return response;
      });
    } catch (DomainException | AccessDeniedException passThrough) {
      throw passThrough;
    } catch (DuplicateKeyException duplicate) {
      throw conflict("CORRECTION_CONFLICT", "The source correction identity is already used.");
    } catch (RuntimeException failure) {
      throw translate(failure);
    }
  }

  private static RuntimeException translate(RuntimeException failure) {
    var cause =
        failure instanceof InvalidDataAccessApiUsageException && failure.getCause() != null
            ? failure.getCause()
            : failure;
    if (cause instanceof ManageReadingCorrectionHandler.CorrectionRefusedException refused)
      return switch (refused.reason()) {
        case STALE_REVISION -> conflict("REVISION_CONFLICT", "The reading has a newer revision.");
        case SCOPE_MISMATCH ->
            conflict("CONCURRENT_RETRY", "The affected results changed; retry the correction.");
        default -> conflict("CORRECTION_CONFLICT", "The corrected reading is not a valid source.");
      };
    if (cause instanceof ReadCorrectionResultScopeHandler.ScopeRefusedException refused)
      return refused.refusal() == ReadCorrectionResultScopeHandler.Refusal.TOO_LARGE
          ? conflict("CORRECTION_CONFLICT", "The correction affects too many results.")
          : conflict("CONCURRENT_RETRY", "The affected results changed; retry the correction.");
    if (cause instanceof ManageCorrectionEffectHandler.EffectRefusedException)
      return conflict(
          "CORRECTION_CONFLICT", "Corrected charges cannot be recalculated from complete sources.");
    if (cause instanceof ReadingSnapshotReadRepository.CorrectionContextUnavailableException)
      return conflict("CORRECTION_CONFLICT", "The corrected reading is not a valid source.");
    if (cause instanceof NoSuchElementException) return DomainException.notFound();
    if (cause instanceof IllegalArgumentException invalid) {
      var message = String.valueOf(invalid.getMessage());
      if (message.equals("IDEMPOTENCY_CONFLICT"))
        return conflict("IDEMPOTENCY_CONFLICT", "The request identity was used for other values.");
      if (message.equals("Unknown reading")) return DomainException.notFound();
      if (message.equals("Stale reading revision"))
        return conflict("REVISION_CONFLICT", "The reading has a newer revision.");
      if (message.equals("Reading identity cannot change")) return invalid("unit");
      if (message.contains("evidence") || message.contains("Evidence"))
        return conflict("CORRECTION_CONFLICT", "The correction evidence is not usable.");
      return DomainException.validation(
          List.of(new ValidationError("correction", "INVALID", "Invalid reading correction.")));
    }
    return failure;
  }

  private static LocalDate month(Instant instant) {
    return instant.atZone(VIETNAM).toLocalDate().withDayOfMonth(1);
  }

  private static String digest(Correct c) {
    var lines =
        new ArrayList<>(
            List.of(
                c.readingId().toString(),
                c.sourceCorrectionId().toString(),
                Long.toString(c.expectedRevision()),
                c.registerValue().stripTrailingZeros().toPlainString(),
                c.observedAt().toString(),
                c.unit(),
                c.evidenceReference().toString(),
                c.reason()));
    if (c.rolloverEvidenceReference() != null)
      lines.add("rollover=" + c.rolloverEvidenceReference());
    var payload = new StringBuilder("F15-READING-CORRECTION-HTTP:v1");
    for (var line : lines) payload.append('\n').append(line.length()).append(':').append(line);
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(payload.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }

  private static DomainException conflict(String code, String message) {
    return DomainException.conflict(code, message);
  }

  private static DomainException invalid(String field) {
    return DomainException.validation(
        List.of(new ValidationError(field, "INVALID", "Invalid " + field + ".")));
  }
}
