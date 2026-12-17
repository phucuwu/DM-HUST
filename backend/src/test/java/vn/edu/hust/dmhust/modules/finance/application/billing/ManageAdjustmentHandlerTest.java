package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageAdjustmentHandlerTest {
  private final UUID actor = UUID.randomUUID(), request = UUID.randomUUID();
  private final UUID originId = UUID.randomUUID(), invoiceId = UUID.randomUUID();
  private final UUID studentId = UUID.randomUUID(), evidenceId = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-10T00:00:00Z");
  private final LocalDate month = LocalDate.of(2026, 11, 1);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final SourceCorrectionReadRepository origins = mock(SourceCorrectionReadRepository.class);
  private final InvoiceReadRepository invoiceReads = mock(InvoiceReadRepository.class);
  private final FinanceBillingGuard billingGuard = mock(FinanceBillingGuard.class);
  private final InvoiceWriteRepository invoiceWrites = mock(InvoiceWriteRepository.class);
  private final PostedBalanceReadRepository balances = mock(PostedBalanceReadRepository.class);
  private final PublicationWriteRepository publication = mock(PublicationWriteRepository.class);
  private final AdjustmentWriteRepository adjustmentWrites = mock(AdjustmentWriteRepository.class);

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  private ManageAdjustmentHandler handler() {
    return handler(Clock.fixed(at, ZoneOffset.UTC));
  }

  private ManageAdjustmentHandler handler(Clock clock) {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new ManageAdjustmentHandler(
        manager,
        clock,
        requests,
        origins,
        invoiceReads,
        billingGuard,
        invoiceWrites,
        balances,
        publication,
        adjustmentWrites,
        JsonMapper.builder().build());
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("AC-S2-F15-006-05")
  @Tag("BR-RT-03")
  void publishesLinkedAdjustmentAgainstPostedChargesAndReplaysOriginalOutcome() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var origin =
        new SourceCorrection(
            originId,
            "READING",
            UUID.randomUUID(),
            "1",
            "2",
            evidenceId,
            "Corrected meter",
            actor,
            at);
    var identity = new InvoiceIdentity(invoiceId, studentId, month);
    when(origins.find(originId)).thenReturn(Optional.of(origin));
    when(invoiceReads.identify(invoiceId)).thenReturn(Optional.of(identity));

    var ref = new BalanceReference(at, 5L);
    when(balances.capture(at)).thenReturn(ref);
    var row =
        new BalanceRow(
            invoiceId,
            "INV-202611-01",
            studentId,
            month,
            LocalDate.of(2026, 12, 15),
            BigInteger.valueOf(500_000),
            BigInteger.ZERO,
            BigInteger.valueOf(500_000),
            BigInteger.valueOf(200_000),
            BigInteger.valueOf(300_000),
            BigInteger.ZERO,
            true,
            Set.of(),
            new KnownPostedAmounts(
                BigInteger.valueOf(500_000), BigInteger.ZERO, BigInteger.valueOf(200_000)),
            ref);
    var totals =
        new BalanceTotals(
            1L,
            BigInteger.valueOf(500_000),
            BigInteger.ZERO,
            BigInteger.valueOf(500_000),
            BigInteger.valueOf(200_000),
            BigInteger.valueOf(300_000),
            BigInteger.ZERO,
            new KnownBalanceTotals(
                BigInteger.valueOf(500_000), BigInteger.valueOf(300_000), BigInteger.ZERO),
            true);
    when(balances.read(eq(ref), any(), eq(Optional.empty()), eq(1000), eq(Optional.empty())))
        .thenReturn(new BalancePage(List.of(row), totals, true, Set.of(), ref, Optional.empty()));
    when(publication.publish(any(), any(), eq(at)))
        .thenReturn(new PublicationWriteRepository.Published(6L, at, 1L, 1L));

    var cached = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(cached.get()));
    doAnswer(
            i -> {
              cached.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());

    var handler = handler();
    var first =
        handler.adjust(
            actor,
            request,
            invoiceId,
            originId,
            BigInteger.valueOf(450_000),
            "Over-read closing register");
    var second =
        handler.adjust(
            actor,
            request,
            invoiceId,
            originId,
            BigInteger.valueOf(450_000),
            "Over-read closing register");

    assertThat(second).isEqualTo(first);
    assertThat(first.adjustments()).hasSize(1);
    assertThat(first.adjustments().getFirst().amount()).isEqualTo(BigInteger.valueOf(-50_000));
    assertThat(first.ledgerRevision()).isEqualTo(6L);
    verify(billingGuard, times(1)).lock(Set.of(studentId));
    verify(invoiceWrites, times(1)).lock(Set.of(identity));
    verify(publication, times(1)).publish(any(), any(), eq(at));
    verify(adjustmentWrites, times(1)).insert(any(), eq(BigInteger.valueOf(500_000)));
    cached.set(null);
    var incomplete = mock(BalancePage.class);
    when(incomplete.reference()).thenReturn(ref);
    when(incomplete.rows()).thenReturn(List.of(row));
    when(incomplete.totals()).thenReturn(totals);
    when(incomplete.complete()).thenReturn(false);
    when(incomplete.nextKey()).thenReturn(Optional.of(row.key()));
    doReturn(incomplete)
        .when(balances)
        .read(eq(ref), any(), eq(Optional.empty()), eq(1000), eq(Optional.empty()));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.adjust(
                actor,
                UUID.randomUUID(),
                invoiceId,
                originId,
                BigInteger.valueOf(450_000),
                "Over-read closing register"))
        .withMessageContaining("Incomplete posted invoice basis");
    verify(incomplete, never()).nextKey();
    verify(publication, times(1)).publish(any(), any(), eq(at));
    verify(adjustmentWrites, times(1)).insert(any(), any());
    when(incomplete.reference()).thenReturn(new BalanceReference(at, 999L));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.adjust(
                actor,
                UUID.randomUUID(),
                invoiceId,
                originId,
                BigInteger.valueOf(450_000),
                "Over-read closing register"))
        .withMessageContaining("Mixed posted balance reference");
    verify(publication, times(1)).publish(any(), any(), eq(at));
    when(incomplete.reference()).thenReturn(ref);
    when(incomplete.complete()).thenReturn(true);
    when(incomplete.rows()).thenReturn(List.of());
    when(incomplete.nextKey()).thenReturn(Optional.empty());
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.adjust(
                actor,
                UUID.randomUUID(),
                invoiceId,
                originId,
                BigInteger.valueOf(450_000),
                "Over-read closing register"))
        .withMessageContaining("Incomplete posted invoice pagination");
    verify(publication, times(1)).publish(any(), any(), eq(at));
    when(incomplete.rows()).thenReturn(List.of(row));
    when(incomplete.nextKey()).thenReturn(Optional.of(row.key()));
    doReturn(incomplete)
        .when(balances)
        .read(eq(ref), any(), eq(Optional.of(row.key())), eq(1000), eq(Optional.empty()));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.adjust(
                actor,
                UUID.randomUUID(),
                invoiceId,
                originId,
                BigInteger.valueOf(450_000),
                "Over-read closing register"))
        .withMessageContaining("Repeated posted balance cursor");
    verify(publication, times(1)).publish(any(), any(), eq(at));
    var outsideScope = mock(BalanceRow.class);
    when(outsideScope.studentAccountId()).thenReturn(UUID.randomUUID());
    when(incomplete.rows()).thenReturn(List.of(outsideScope));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.adjust(
                actor,
                UUID.randomUUID(),
                invoiceId,
                originId,
                BigInteger.valueOf(450_000),
                "Over-read closing register"))
        .withMessageContaining("Unexpected posted balance student scope");
    verify(publication, times(1)).publish(any(), any(), eq(at));
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void currentChargeSnapshotUsesAdmissionTimeAfterInvoiceGuardWait() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var clock = mock(Clock.class);
    when(clock.instant()).thenReturn(at);
    var admitted = at.plusSeconds(10);
    var identity = new InvoiceIdentity(invoiceId, studentId, month);
    when(requests.claim(any())).thenReturn(Optional.empty());
    when(origins.find(originId))
        .thenReturn(
            Optional.of(
                new SourceCorrection(
                    originId,
                    "READING",
                    UUID.randomUUID(),
                    "1",
                    "2",
                    evidenceId,
                    "Actual correction",
                    actor,
                    at)));
    when(invoiceReads.identify(invoiceId)).thenReturn(Optional.of(identity));
    doAnswer(
            call -> {
              when(clock.instant()).thenReturn(admitted);
              return null;
            })
        .when(invoiceWrites)
        .lock(Set.of(identity));
    when(balances.capture(admitted)).thenThrow(new IllegalStateException("FRESH_SNAPSHOT_PROBE"));
    assertThatThrownBy(() ->
            handler(clock)
                .adjust(actor, request, invoiceId, originId, BigInteger.ONE, "Recalculate"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("FRESH_SNAPSHOT_PROBE");
    verify(balances).capture(admitted);
    verify(balances, never()).capture(at);
    verifyNoInteractions(publication, adjustmentWrites);
    verify(requests, never()).complete(any(), any());
  }
}
