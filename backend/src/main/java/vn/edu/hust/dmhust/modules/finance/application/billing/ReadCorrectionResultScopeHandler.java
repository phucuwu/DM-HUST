package vn.edu.hust.dmhust.modules.finance.application.billing;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.Selection;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/**
 * Reads the current generated month results of an explicitly admitted student/month scope for a
 * source correction. The caller supplies the admitted keys from a stable source admission and
 * already holds fresh authorization and the student billing guards for every admitted student in
 * its write transaction; this handler takes no lock and writes nothing.
 *
 * <p>The admitted keys are checked against the existing room-scoped discovery: every issued invoice
 * with a matching utility line and every current PREVIEW/NO_CHARGE result in the month window must
 * be admitted. Anything outside the admitted keys is refused as unknown scope, never treated as
 * unaffected. A key without a result is reported as ABSENT, not as a zero charge.
 */
public final class ReadCorrectionResultScopeHandler {
  /** Matches the existing atomic adjustment/discovery bound. */
  public static final int LIMIT = 250;

  public record Key(UUID studentAccountId, LocalDate billingMonth) {
    public Key {
      Objects.requireNonNull(studentAccountId);
      Objects.requireNonNull(billingMonth);
      if (billingMonth.getDayOfMonth() != 1)
        throw new IllegalArgumentException("Invalid billing month");
    }
  }

  public enum State {
    ABSENT,
    PREVIEW,
    NO_CHARGE,
    ISSUED
  }

  public record Result(
      Key key,
      State state,
      UUID resultId,
      long revision,
      UUID currentRevisionId,
      UUID originalInvoiceId) {
    public Result {
      Objects.requireNonNull(key);
      Objects.requireNonNull(state);
      if (state == State.ABSENT) {
        if (resultId != null
            || currentRevisionId != null
            || originalInvoiceId != null
            || revision != 0) throw new IllegalArgumentException("Absent result has facts");
      } else {
        Objects.requireNonNull(resultId);
        Objects.requireNonNull(currentRevisionId);
        if (revision < 1
            || (state == State.ISSUED && originalInvoiceId == null)
            || (state == State.NO_CHARGE && originalInvoiceId != null))
          throw new IllegalArgumentException("Inconsistent current result identity");
      }
    }

    /** A preview that was reopened after issuance and retains its original invoice. */
    public boolean reopened() {
      return state == State.PREVIEW && originalInvoiceId != null;
    }
  }

  public record Request(
      Set<UUID> roomIds,
      Meter.Utility utility,
      LocalDate fromMonth,
      LocalDate untilMonthExclusive,
      Set<Key> admitted) {
    public Request {
      roomIds = Set.copyOf(roomIds);
      admitted = Set.copyOf(admitted);
      Objects.requireNonNull(utility);
      Objects.requireNonNull(fromMonth);
      Objects.requireNonNull(untilMonthExclusive);
      if (fromMonth.getDayOfMonth() != 1
          || untilMonthExclusive.getDayOfMonth() != 1
          || !untilMonthExclusive.isAfter(fromMonth))
        throw new IllegalArgumentException("Invalid correction month window");
      for (var key : admitted)
        if (key.billingMonth().isBefore(fromMonth)
            || !key.billingMonth().isBefore(untilMonthExclusive))
          throw new IllegalArgumentException("Admitted key outside the correction window");
    }
  }

  public record Scope(List<Result> results, String token) {
    public Scope {
      results = List.copyOf(results);
      if (!Objects.requireNonNull(token).matches("[0-9a-f]{64}"))
        throw new IllegalArgumentException("Invalid scope token");
    }

    /** No admitted key and no generated result anywhere in the checked scope. */
    public boolean empty() {
      return results.isEmpty();
    }

    /** Admitted results that have generated Finance state (everything except ABSENT). */
    public List<Result> generated() {
      return results.stream().filter(r -> r.state() != State.ABSENT).toList();
    }
  }

  public enum Refusal {
    TOO_LARGE,
    UNKNOWN_SCOPE,
    STALE
  }

  /** Typed refusal; the bounded sample is diagnostic and never an accepted target set. */
  public static final class ScopeRefusedException extends IllegalStateException {
    private final Refusal refusal;
    private final List<Key> sample;

    public ScopeRefusedException(Refusal refusal, List<Key> sample) {
      super("Correction result scope refused: " + Objects.requireNonNull(refusal));
      this.refusal = refusal;
      this.sample = List.copyOf(sample);
      if (this.sample.size() > LIMIT + 1)
        throw new IllegalArgumentException("Invalid refusal sample");
    }

    public Refusal refusal() {
      return refusal;
    }

    public List<Key> sample() {
      return sample;
    }
  }

  private static final Comparator<Key> ORDER =
      Comparator.comparing(Key::studentAccountId).thenComparing(Key::billingMonth);

  private final BillingIssueSelectionReadRepository selections;
  private final UtilityCorrectionTargetReadRepository issued;
  private final UnissuedUtilityCorrectionTargetReadRepository unissued;

  public ReadCorrectionResultScopeHandler(
      BillingIssueSelectionReadRepository selections,
      UtilityCorrectionTargetReadRepository issued,
      UnissuedUtilityCorrectionTargetReadRepository unissued) {
    this.selections = Objects.requireNonNull(selections);
    this.issued = Objects.requireNonNull(issued);
    this.unissued = Objects.requireNonNull(unissued);
  }

  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  public Scope discover(Request request) {
    Objects.requireNonNull(request);
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Correction result discovery requires caller guarded write transaction");
    if (request.admitted().size() > LIMIT || request.roomIds().size() > LIMIT)
      throw new ScopeRefusedException(
          Refusal.TOO_LARGE, request.admitted().stream().sorted(ORDER).limit(LIMIT + 1).toList());

    var current = new TreeMap<Key, Result>(ORDER);
    var byMonth = new TreeMap<LocalDate, Set<UUID>>();
    for (var key : request.admitted())
      byMonth.computeIfAbsent(key.billingMonth(), m -> new HashSet<>()).add(key.studentAccountId());
    for (var month : byMonth.entrySet()) {
      for (var selection : selections.read(month.getKey(), month.getValue())) {
        var result = result(selection);
        if (!request.admitted().contains(result.key())
            || current.putIfAbsent(result.key(), result) != null)
          throw new IllegalStateException("Inconsistent admitted result selection");
      }
    }
    if (!current.keySet().equals(request.admitted()))
      throw new IllegalStateException("Incomplete admitted result selection");

    var unknown = new TreeSet<Key>(ORDER);
    var stale = new TreeSet<Key>(ORDER);
    List<vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity> invoices;
    try {
      invoices =
          issued.issuedTargets(
              request.roomIds(),
              request.utility(),
              request.fromMonth(),
              request.untilMonthExclusive());
    } catch (RuntimeException failure) {
      if (persistenceCause(failure)
          instanceof UtilityCorrectionTargetReadRepository.TargetLimitExceededException)
        throw new ScopeRefusedException(Refusal.TOO_LARGE, List.of());
      throw failure;
    }
    for (var invoice : invoices) {
      var key = new Key(invoice.studentAccountId(), invoice.billingMonth());
      var admitted = current.get(key);
      if (admitted == null) unknown.add(key);
      else if (!invoice.invoiceId().equals(admitted.originalInvoiceId())) stale.add(key);
    }
    try {
      // Empty means no current PREVIEW/NO_CHARGE result exists in the window (or no room).
      unissued.targets(
          request.roomIds(), request.utility(), request.fromMonth(), request.untilMonthExclusive());
    } catch (RuntimeException failure) {
      if (!(persistenceCause(failure)
          instanceof UnissuedUtilityCorrectionTargetReadRepository.ScopeUnavailableException scope))
        throw failure;
      if (scope.reason()
          == UnissuedUtilityCorrectionTargetReadRepository.Reason.TARGET_LIMIT_EXCEEDED)
        throw new ScopeRefusedException(
            Refusal.TOO_LARGE,
            scope.sample().stream()
                .map(t -> new Key(t.studentAccountId(), t.billingMonth()))
                .toList());
      // The persisted dependency scope stays unknown: only an explicitly admitted key may cover
      // a candidate, and the candidate must be the exact current identity read under the guard.
      for (var target : scope.sample()) {
        var key = new Key(target.studentAccountId(), target.billingMonth());
        var admitted = current.get(key);
        if (admitted == null) unknown.add(key);
        else if (!admitted.resultId().equals(target.resultId())
            || admitted.revision() != target.revision()
            || !admitted.currentRevisionId().equals(target.currentRevisionId())
            || !admitted.state().name().equals(target.state().name())) stale.add(key);
      }
    }
    if (!unknown.isEmpty())
      throw new ScopeRefusedException(
          Refusal.UNKNOWN_SCOPE, unknown.stream().limit(LIMIT + 1).toList());
    if (!stale.isEmpty())
      throw new ScopeRefusedException(Refusal.STALE, stale.stream().limit(LIMIT + 1).toList());
    var results = List.copyOf(current.values());
    return new Scope(results, token(request, results));
  }

  /**
   * The conservative server admission used until a stable full-room source admission exists
   * (correction-building-blocks, "Still open for Section 2.3"): every issued invoice with a line of
   * the utility in the touched rooms, plus every current PREVIEW/NO_CHARGE result anywhere in the
   * month window, becomes an admitted key. Run inside the caller's write transaction before it
   * takes the student guards; {@link #recheck} under the guards then refuses any change since.
   */
  // TRACE: US-S2-F15-002 US-S2-F15-007 AC-S2-F15-002-08 AC-S2-F15-007-02
  public Request admitConservatively(
      Set<UUID> roomIds, Meter.Utility utility, LocalDate fromMonth, LocalDate untilMonth) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Correction result admission requires caller write transaction");
    var rooms = Set.copyOf(roomIds);
    if (rooms.size() > LIMIT) throw new ScopeRefusedException(Refusal.TOO_LARGE, List.of());
    var keys = new TreeSet<Key>(ORDER);
    try {
      for (var invoice : issued.issuedTargets(rooms, utility, fromMonth, untilMonth))
        keys.add(new Key(invoice.studentAccountId(), invoice.billingMonth()));
    } catch (RuntimeException failure) {
      if (persistenceCause(failure)
          instanceof UtilityCorrectionTargetReadRepository.TargetLimitExceededException)
        throw new ScopeRefusedException(Refusal.TOO_LARGE, List.of());
      throw failure;
    }
    try {
      unissued.targets(rooms, utility, fromMonth, untilMonth);
    } catch (RuntimeException failure) {
      if (!(persistenceCause(failure)
          instanceof UnissuedUtilityCorrectionTargetReadRepository.ScopeUnavailableException scope))
        throw failure;
      if (scope.reason()
          == UnissuedUtilityCorrectionTargetReadRepository.Reason.TARGET_LIMIT_EXCEEDED)
        throw new ScopeRefusedException(Refusal.TOO_LARGE, List.of());
      for (var target : scope.sample())
        keys.add(new Key(target.studentAccountId(), target.billingMonth()));
    }
    if (keys.size() > LIMIT)
      throw new ScopeRefusedException(Refusal.TOO_LARGE, keys.stream().limit(LIMIT + 1).toList());
    return new Request(rooms, utility, fromMonth, untilMonth, keys);
  }

  /**
   * A typed refusal thrown by a Spring {@code @Repository} adapter arrives wrapped by the
   * persistence exception translation; this returns the original exception.
   */
  private static Throwable persistenceCause(RuntimeException failure) {
    return failure instanceof org.springframework.dao.InvalidDataAccessApiUsageException
            && failure.getCause() != null
        ? failure.getCause()
        : failure;
  }

  /** Rereads the scope and refuses with STALE unless it still has the expected token. */
  // TRACE: US-S2-F15-007 AC-S2-F15-007-01 AC-S2-F15-007-02 BR-RT-03
  public Scope recheck(Request request, String expectedToken) {
    Objects.requireNonNull(expectedToken);
    var fresh = discover(request);
    if (!fresh.token().equals(expectedToken))
      throw new ScopeRefusedException(
          Refusal.STALE, fresh.results().stream().map(Result::key).limit(LIMIT + 1).toList());
    return fresh;
  }

  private static Result result(Selection selection) {
    var key = new Key(selection.studentAccountId(), selection.billingMonth());
    return switch (selection.state()) {
      case MISSING -> new Result(key, State.ABSENT, null, 0, null, null);
      case PREVIEW ->
          new Result(
              key,
              State.PREVIEW,
              selection.resultId(),
              selection.revision(),
              selection.basisRevisionId(),
              selection.invoiceId());
      case NO_CHARGE ->
          new Result(
              key,
              State.NO_CHARGE,
              selection.resultId(),
              selection.revision(),
              selection.basisRevisionId(),
              null);
      case ISSUED ->
          new Result(
              key,
              State.ISSUED,
              selection.resultId(),
              selection.revision(),
              selection.basisRevisionId(),
              selection.invoiceId());
    };
  }

  private static String token(Request request, List<Result> results) {
    var text = new StringBuilder("F15-CORRECTION-RESULT-SCOPE:v1\n");
    text.append(request.utility())
        .append('\n')
        .append(request.fromMonth())
        .append('\n')
        .append(request.untilMonthExclusive());
    request.roomIds().stream().sorted().forEach(room -> text.append("\nroom=").append(room));
    for (var r : results)
      text.append("\nresult=")
          .append(r.key().studentAccountId())
          .append(',')
          .append(r.key().billingMonth())
          .append(',')
          .append(r.state())
          .append(',')
          .append(r.resultId())
          .append(',')
          .append(r.revision())
          .append(',')
          .append(r.currentRevisionId())
          .append(',')
          .append(r.originalInvoiceId());
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(text.toString().getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException error) {
      throw new IllegalStateException("SHA-256 unavailable", error);
    }
  }
}
