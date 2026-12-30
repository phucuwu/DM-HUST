package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadCorrectionResultScopeHandler.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.Selection;
import vn.edu.hust.dmhust.modules.finance.domain.InvoiceIdentity;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

class ReadCorrectionResultScopeHandlerTest {
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private final BillingIssueSelectionReadRepository selections =
      mock(BillingIssueSelectionReadRepository.class);
  private final UtilityCorrectionTargetReadRepository issued =
      mock(UtilityCorrectionTargetReadRepository.class);
  private final UnissuedUtilityCorrectionTargetReadRepository unissued =
      mock(UnissuedUtilityCorrectionTargetReadRepository.class);
  private final ReadCorrectionResultScopeHandler handler =
      new ReadCorrectionResultScopeHandler(selections, issued, unissued);
  private final UUID room = UUID.randomUUID();

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.clear();
  }

  private void writable() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
  }

  private Request request(UUID... students) {
    var keys = new HashSet<Key>();
    for (var s : students) keys.add(new Key(s, MONTH));
    return new Request(Set.of(room), Meter.Utility.WATER, MONTH, MONTH.plusMonths(1), keys);
  }

  private static Selection preview(UUID student, UUID result, UUID revision, UUID invoice) {
    return new Selection(
        student,
        MONTH,
        BillingIssueSelectionReadRepository.State.PREVIEW,
        result,
        2,
        revision,
        invoice,
        invoice == null ? null : BigInteger.TEN,
        invoice == null ? null : MONTH.plusMonths(1).withDayOfMonth(15),
        invoice == null ? null : Instant.parse("2026-11-20T00:00:00Z"));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void discoveryNeedsAWriteTransactionAndRefusesOversizedScopeBeforeAnyRead() {
    assertThatIllegalStateException().isThrownBy(() -> handler.discover(request()));
    writable();
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException().isThrownBy(() -> handler.discover(request()));
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    var students = new UUID[251];
    for (int i = 0; i < students.length; i++) students[i] = UUID.randomUUID();
    assertThatThrownBy(() -> handler.discover(request(students)))
        .isInstanceOfSatisfying(
            ScopeRefusedException.class, e -> assertThat(e.refusal()).isEqualTo(Refusal.TOO_LARGE));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            new Request(
                Set.of(room),
                Meter.Utility.WATER,
                MONTH,
                MONTH.plusMonths(1),
                Set.of(new Key(UUID.randomUUID(), MONTH.plusMonths(1)))));
    verifyNoInteractions(selections, issued, unissued);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void admittedReopenedPreviewAndAbsentKeyFormAStableTokenedScope() {
    writable();
    UUID reopened = UUID.randomUUID(), absent = UUID.randomUUID();
    UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
    when(selections.read(eq(MONTH), any()))
        .thenReturn(
            List.of(
                preview(reopened, result, revision, invoice),
                new Selection(
                    absent,
                    MONTH,
                    BillingIssueSelectionReadRepository.State.MISSING,
                    null,
                    0,
                    null,
                    null,
                    null,
                    null,
                    null)));
    when(issued.issuedTargets(any(), any(), any(), any()))
        .thenReturn(List.of(new InvoiceIdentity(invoice, reopened, MONTH)));
    when(unissued.targets(any(), any(), any(), any()))
        .thenThrow(
            new UnissuedUtilityCorrectionTargetReadRepository.ScopeUnavailableException(
                UnissuedUtilityCorrectionTargetReadRepository.Reason.UNKNOWN_PERSISTED_SCOPE,
                List.of(
                    new UnissuedUtilityCorrectionTargetReadRepository.Target(
                        result,
                        reopened,
                        MONTH,
                        UnissuedUtilityCorrectionTargetReadRepository.State.PREVIEW,
                        2,
                        revision))));
    var scope = handler.discover(request(reopened, absent));
    assertThat(scope.results()).hasSize(2);
    assertThat(scope.generated())
        .singleElement()
        .satisfies(r -> {
          assertThat(r.reopened()).isTrue();
          assertThat(r.originalInvoiceId()).isEqualTo(invoice);
        });
    assertThat(scope.results())
        .filteredOn(r -> r.key().studentAccountId().equals(absent))
        .singleElement()
        .extracting(Result::state)
        .isEqualTo(State.ABSENT);
    assertThat(handler.recheck(request(reopened, absent), scope.token())).isEqualTo(scope);
    assertThatThrownBy(() -> handler.recheck(request(reopened, absent), "0".repeat(64)))
        .isInstanceOfSatisfying(
            ScopeRefusedException.class, e -> assertThat(e.refusal()).isEqualTo(Refusal.STALE));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void unadmittedCandidatesMismatchedIdentitiesAndOverflowAreTypedRefusals() {
    writable();
    UUID admitted = UUID.randomUUID(), other = UUID.randomUUID();
    UUID result = UUID.randomUUID(), revision = UUID.randomUUID();
    when(selections.read(eq(MONTH), any()))
        .thenReturn(List.of(preview(admitted, result, revision, null)));
    when(issued.issuedTargets(any(), any(), any(), any()))
        .thenReturn(List.of(new InvoiceIdentity(UUID.randomUUID(), other, MONTH)));
    when(unissued.targets(any(), any(), any(), any())).thenReturn(List.of());
    assertThatThrownBy(() -> handler.discover(request(admitted)))
        .isInstanceOfSatisfying(
            ScopeRefusedException.class,
            e -> {
              assertThat(e.refusal()).isEqualTo(Refusal.UNKNOWN_SCOPE);
              assertThat(e.sample()).containsExactly(new Key(other, MONTH));
            });

    when(issued.issuedTargets(any(), any(), any(), any())).thenReturn(List.of());
    when(unissued.targets(any(), any(), any(), any()))
        .thenThrow(
            new UnissuedUtilityCorrectionTargetReadRepository.ScopeUnavailableException(
                UnissuedUtilityCorrectionTargetReadRepository.Reason.UNKNOWN_PERSISTED_SCOPE,
                List.of(
                    new UnissuedUtilityCorrectionTargetReadRepository.Target(
                        result,
                        admitted,
                        MONTH,
                        UnissuedUtilityCorrectionTargetReadRepository.State.PREVIEW,
                        3,
                        UUID.randomUUID()))));
    assertThatThrownBy(() -> handler.discover(request(admitted)))
        .isInstanceOfSatisfying(
            ScopeRefusedException.class, e -> assertThat(e.refusal()).isEqualTo(Refusal.STALE));

    reset(unissued);
    when(unissued.targets(any(), any(), any(), any())).thenReturn(List.of());
    when(issued.issuedTargets(any(), any(), any(), any()))
        .thenThrow(new UtilityCorrectionTargetReadRepository.TargetLimitExceededException());
    assertThatThrownBy(() -> handler.discover(request(admitted)))
        .isInstanceOfSatisfying(
            ScopeRefusedException.class, e -> assertThat(e.refusal()).isEqualTo(Refusal.TOO_LARGE));
  }
}
