package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.math.BigInteger;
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
import vn.edu.hust.dmhust.modules.finance.application.audit.FinanceAudit;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Kind;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Posting;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.Stream;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/** Internal linked charge-adjustment workflow after fresh caller authorization. */
public final class ManageAdjustmentHandler {
  @FunctionalInterface
  private interface Publish {
    PublicationWriteRepository.Published apply(
        List<Posting> postings,
        List<PublicationWriteRepository.Outcome> outcomes,
        Instant requestedAt);
  }

  private static final BigInteger MONEY_LIMIT = BigInteger.TEN.pow(28);

  public record Target(UUID invoiceId, BigInteger correctedCharges) {
    public Target {
      Objects.requireNonNull(invoiceId);
      Objects.requireNonNull(correctedCharges);
      if (correctedCharges.signum() < 0 || correctedCharges.compareTo(MONEY_LIMIT) >= 0)
        throw new IllegalArgumentException("Invalid unsigned money bound");
    }
  }

  public record Outcome(
      UUID sourceCorrectionId,
      List<ChargeAdjustment> adjustments,
      List<UUID> zeroDeltaInvoices,
      Long ledgerRevision,
      Instant postedAt) {
    public Outcome {
      Objects.requireNonNull(sourceCorrectionId);
      adjustments = List.copyOf(adjustments);
      zeroDeltaInvoices = List.copyOf(zeroDeltaInvoices);
      if (!adjustments.isEmpty() && (ledgerRevision == null || postedAt == null))
        throw new IllegalArgumentException("Missing publication metadata on recorded adjustments");
    }
  }

  private final TransactionTemplate transaction;
  private final Clock clock;
  private final ChargeAdjustmentPolicy policy = new ChargeAdjustmentPolicy();
  private final Function<FinanceRequest, Optional<String>> claim;
  private final BiConsumer<FinanceRequest, String> complete;
  private final Function<UUID, Optional<SourceCorrection>> findOrigin;
  private final Function<UUID, Optional<InvoiceIdentity>> identifyInvoice;
  private final Consumer<Set<UUID>> lockStudents;
  private final Consumer<Set<InvoiceIdentity>> lockInvoices;
  private final PostedBalanceReadRepository balances;
  private final Publish publish;
  private final BiConsumer<ChargeAdjustment, BigInteger> insertAdjustment;
  private final Consumer<AuditEntry> audit;
  private final ObjectReader reader;
  private final ObjectWriter writer;

  public ManageAdjustmentHandler(
      PlatformTransactionManager manager,
      Clock clock,
      RequestWriteRepository requests,
      SourceCorrectionReadRepository origins,
      InvoiceReadRepository invoiceReads,
      FinanceBillingGuard billingGuard,
      InvoiceWriteRepository invoiceWrites,
      PostedBalanceReadRepository balances,
      PublicationWriteRepository publication,
      AdjustmentWriteRepository adjustmentWrites,
      ObjectMapper json,
      Consumer<AuditEntry> audit) {
    transaction = new TransactionTemplate(Objects.requireNonNull(manager));
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_MANDATORY);
    this.clock = Objects.requireNonNull(clock);
    claim = Objects.requireNonNull(requests)::claim;
    complete = requests::complete;
    findOrigin = Objects.requireNonNull(origins)::find;
    identifyInvoice = Objects.requireNonNull(invoiceReads)::identify;
    lockStudents = Objects.requireNonNull(billingGuard)::lock;
    lockInvoices = Objects.requireNonNull(invoiceWrites)::lock;
    this.balances = Objects.requireNonNull(balances);
    publish = Objects.requireNonNull(publication)::publish;
    insertAdjustment = Objects.requireNonNull(adjustmentWrites)::insert;
    this.audit = Objects.requireNonNull(audit);
    reader =
        Objects.requireNonNull(json)
            .readerFor(Outcome.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    writer = json.writer();
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 AC-S2-F15-006-05 BR-RT-03
  public Outcome adjust(
      UUID actor,
      UUID requestId,
      UUID invoiceId,
      UUID sourceCorrectionId,
      BigInteger correctedCharges,
      String reason) {
    return apply(
        actor,
        requestId,
        sourceCorrectionId,
        List.of(new Target(invoiceId, correctedCharges)),
        reason);
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 AC-S2-F15-006-05 BR-RT-03
  // TRACE: US-S2-F15-010 AC-S2-F15-010-01
  public Outcome apply(
      UUID actor, UUID requestId, UUID sourceCorrectionId, List<Target> targets, String reason) {
    Objects.requireNonNull(actor);
    Objects.requireNonNull(sourceCorrectionId);
    var orderedTargets =
        List.copyOf(targets).stream().sorted(Comparator.comparing(Target::invoiceId)).toList();
    if (orderedTargets.isEmpty()
        || orderedTargets.size() > 250
        || orderedTargets.stream().map(Target::invoiceId).distinct().count()
            != orderedTargets.size()
        || reason == null
        || reason.isBlank()
        || reason.codePointCount(0, reason.length()) > 1000)
      throw new IllegalArgumentException("Invalid adjustment targets or reason");
    var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
    var key =
        new FinanceRequest(
            actor,
            "CHARGE_ADJUST_V1",
            sourceCorrectionId.toString(),
            requestId,
            digest(sourceCorrectionId, orderedTargets, reason),
            at);
    return transaction.execute(status -> {
      if (!TransactionSynchronizationManager.isActualTransactionActive()
          || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
        throw new IllegalStateException(
            "Charge adjustment requires an authorized caller write transaction");
      var replay = claim.apply(key);
      if (replay.isPresent()) {
        Outcome original = Objects.requireNonNull(reader.readValue(replay.get()));
        if (!original.sourceCorrectionId().equals(sourceCorrectionId))
          throw new IllegalStateException("Invalid original adjustment response snapshot");
        return original;
      }
      var origin =
          findOrigin
              .apply(sourceCorrectionId)
              .orElseThrow(() -> new IllegalArgumentException("Unknown source correction"));
      if (origin.recordedAt().isAfter(at))
        throw new IllegalArgumentException("Future source correction origin");

      var identities = new LinkedHashMap<UUID, InvoiceIdentity>();
      var studentIds = new LinkedHashSet<UUID>();
      for (Target target : orderedTargets) {
        var id =
            identifyInvoice
                .apply(target.invoiceId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown Finance invoice"));
        identities.put(target.invoiceId(), id);
        studentIds.add(id.studentAccountId());
      }
      lockStudents.accept(Set.copyOf(studentIds));
      lockInvoices.accept(Set.copyOf(identities.values()));

      var snapshot = loadSnapshot(Set.copyOf(studentIds), at);
      var proposals = new ArrayList<ChargeAdjustmentPolicy.Proposal>();
      for (Target target : orderedTargets) {
        proposals.add(policy.propose(target.invoiceId(), target.correctedCharges(), snapshot));
      }

      var postings = new ArrayList<Posting>();
      var outcomes = new ArrayList<PublicationWriteRepository.Outcome>();
      var pendingIds = new HashMap<UUID, UUID>();
      var zeroDelta = new ArrayList<UUID>();
      for (var proposal : proposals) {
        if (proposal.delta().signum() == 0) {
          zeroDelta.add(proposal.invoiceId());
          continue;
        }
        var adjustmentId = UUID.randomUUID();
        pendingIds.put(proposal.invoiceId(), adjustmentId);
        var identity = identities.get(proposal.invoiceId());
        postings.add(
            new Posting(
                UUID.randomUUID(),
                proposal.invoiceId(),
                Kind.ADJUSTMENT,
                proposal.delta(),
                adjustmentId,
                actor));
        outcomes.add(
            new PublicationWriteRepository.Outcome(
                UUID.randomUUID(),
                adjustmentId,
                sourceCorrectionId.toString(),
                identity.studentAccountId(),
                identity.studentAccountId(),
                "STUDENT",
                "CHARGE_ADJUSTED",
                Stream.NOTICE,
                null,
                "ADJUSTMENT",
                adjustmentId.toString()));
        outcomes.add(
            new PublicationWriteRepository.Outcome(
                UUID.randomUUID(),
                adjustmentId,
                sourceCorrectionId.toString(),
                identity.studentAccountId(),
                null,
                "ACCOMMODATION",
                "FINANCIAL_READINESS_CHANGED",
                Stream.READINESS,
                null,
                "ADJUSTMENT",
                adjustmentId.toString()));
      }

      if (postings.isEmpty()) {
        var none = new Outcome(sourceCorrectionId, List.of(), zeroDelta, null, null);
        complete.accept(key, writer.writeValueAsString(none));
        return none;
      }

      var published = publish.apply(postings, outcomes, at);
      var recorded = new ArrayList<ChargeAdjustment>();
      for (var proposal : proposals) {
        if (proposal.delta().signum() == 0) continue;
        var identity = identities.get(proposal.invoiceId());
        var adjustment =
            new ChargeAdjustment(
                pendingIds.get(proposal.invoiceId()),
                proposal.invoiceId(),
                proposal.delta(),
                reason,
                actor,
                published.postedAt(),
                identity.billingMonth(),
                sourceCorrectionId,
                published.revision());
        insertAdjustment.accept(adjustment, proposal.previousCharges());
        audit.accept(
            FinanceAudit.byFinanceStaff(
                actor,
                FinanceAudit.CHARGE_ADJUSTED,
                FinanceAudit.TARGET_ADJUSTMENT,
                adjustment.id(),
                FinanceAudit.values(
                    "invoiceId",
                    proposal.invoiceId(),
                    "adjustedBefore",
                    proposal.previousCharges()),
                FinanceAudit.values(
                    "delta", proposal.delta(),
                    "adjustedAfter", proposal.correctedCharges(),
                    "sourceCorrectionId", sourceCorrectionId,
                    "ledgerRevision", published.revision()),
                reason,
                FinanceAudit.monthStart(identity.billingMonth())));
        recorded.add(adjustment);
      }
      var outcome =
          new Outcome(
              sourceCorrectionId, recorded, zeroDelta, published.revision(), published.postedAt());
      complete.accept(key, writer.writeValueAsString(outcome));
      return outcome;
    });
  }

  private PostedBalancePolicy.Snapshot loadSnapshot(Set<UUID> studentIds, Instant at) {
    var ref = balances.capture(at);
    var filter =
        new BalanceFilter(
            Optional.of(studentIds), Optional.empty(), Optional.empty(), BalanceFilter.Status.ALL);
    var rows = new ArrayList<BalanceRow>();
    Optional<InvoiceKey> cursor = Optional.empty();
    var seenCursors = new HashSet<InvoiceKey>();
    BalanceTotals totals;
    BalanceTotals firstTotals = null;
    boolean complete;
    do {
      var page = balances.read(ref, filter, cursor, 1000, Optional.empty());
      if (!ref.equals(page.reference()))
        throw new IllegalStateException("Mixed posted balance reference blocks adjustment");
      if (page.rows().stream().anyMatch(row -> !studentIds.contains(row.studentAccountId())))
        throw new IllegalStateException(
            "Unexpected posted balance student scope blocks adjustment");
      rows.addAll(page.rows());
      totals = page.totals();
      if (firstTotals == null) firstTotals = totals;
      else if (!firstTotals.equals(totals))
        throw new IllegalStateException("Changed posted balance totals block adjustment");
      complete = page.complete();
      if (!complete)
        throw new IllegalStateException("Incomplete posted invoice basis blocks adjustment");
      cursor = page.nextKey();
      if (cursor.isPresent() && !seenCursors.add(cursor.orElseThrow()))
        throw new IllegalStateException("Repeated posted balance cursor blocks adjustment");
    } while (cursor.isPresent());
    if (rows.size() != totals.invoiceCount())
      throw new IllegalStateException("Incomplete posted invoice pagination blocks adjustment");
    var known = new ArrayList<PostedBalancePolicy.Balance>(rows.size());
    for (BalanceRow row : rows) {
      known.add(
          new PostedBalancePolicy.Balance(
              row.invoiceId(),
              row.adjustedCharges(),
              row.netReceipts(),
              row.positiveOutstanding(),
              row.credit()));
    }
    return new PostedBalancePolicy.Snapshot(
        true, known, Optional.of(totals.positiveOutstanding()), Optional.of(totals.credit()));
  }

  private static String digest(UUID originId, List<Target> targets, String reason) {
    var payload = new StringBuilder("F15-CHARGE-ADJUST:v1");
    payload.append('\n').append(originId);
    for (Target t : targets) {
      String line = t.invoiceId() + "=" + t.correctedCharges().toString();
      payload.append('\n').append(line.length()).append(':').append(line);
    }
    payload.append('\n').append(reason.length()).append(':').append(reason);
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(payload.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }
}
