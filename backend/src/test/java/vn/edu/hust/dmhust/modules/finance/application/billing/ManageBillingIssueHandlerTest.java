package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageBillingIssueHandlerTest {
  private final UUID actor = UUID.randomUUID(),
      student = UUID.randomUUID(),
      result = UUID.randomUUID(),
      revision = UUID.randomUUID();
  private final LocalDate month = LocalDate.of(2026, 11, 1), due = LocalDate.of(2026, 12, 15);
  private final Instant at = Instant.parse("2026-12-02T00:00:00Z");
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final FinanceBillingGuard guards = mock(FinanceBillingGuard.class);
  private final BillingIssueSelectionReadRepository selections =
      mock(BillingIssueSelectionReadRepository.class);
  private final MonthResultReadRepository results = mock(MonthResultReadRepository.class);
  private final MonthlyChargeAdmission calculation = mock(MonthlyChargeAdmission.class);
  private final BillingIssueWriteRepository issues = mock(BillingIssueWriteRepository.class);
  private final MonthlyChargeBasis basis = new MonthlyChargeBasis(JsonMapper.builder().build());

  private MonthlyChargeAdmission.Calculation charge(String source, String coverage) {
    var line =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            UUID.fromString("00000000-0000-0000-0000-000000000011"),
            UUID.fromString("00000000-0000-0000-0000-000000000012"),
            month,
            BillingIssueRecord.Kind.RENT,
            1,
            30,
            BigDecimal.ONE,
            "{\"monthlyRate\":3000}",
            BigInteger.valueOf(100),
            "round-v1",
            "assignment-v1",
            "{\"stay\":\"v1\"}",
            "rent-v1",
            null,
            null);
    return new MonthlyChargeAdmission.Calculation(
        student, month, Instant.parse("2026-12-02T00:00:00Z"), List.of(line), source, coverage);
  }

  private Selection preview() {
    return new Selection(
        student, month, State.PREVIEW, result, 1, revision, null, null, null, null);
  }

  private void retained(MonthlyChargeAdmission.Calculation c, String coverage) {
    when(results.find(result))
        .thenReturn(
            Optional.of(
                new MonthResultReadRepository.Current(
                    result,
                    student,
                    month,
                    "PREVIEW",
                    1,
                    Optional.empty(),
                    new MonthResultReadRepository.Revision(
                        revision,
                        1,
                        "PREVIEW",
                        basis.evaluate(c).previewJson(),
                        coverage,
                        at,
                        actor,
                        null))));
  }

  private ManageBillingIssueHandler handler() {
    return new ManageBillingIssueHandler(
        manager,
        Clock.fixed(at, ZoneOffset.UTC),
        ZoneId.of("Asia/Ho_Chi_Minh"),
        requests,
        guards,
        selections,
        results,
        calculation,
        issues,
        JsonMapper.builder().build(),
        entry -> {});
  }

  private ManageBillingIssueHandler.Outcome issue() {
    return handler()
        .issue(
            actor,
            UUID.randomUUID(),
            month,
            due,
            ManageBillingIssueHandler.batchRevision(List.of(preview())),
            Map.of(student, revision));
  }

  @BeforeEach
  void command() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(requests.claim(any())).thenReturn(Optional.empty());
    when(selections.read(month, Set.of(student))).thenReturn(List.of(preview()));
    var c = charge("{\"sourceRevision\":\"v1\"}", "{\"complete\":true}");
    when(calculation.admit(month, Set.of(student), Set.of(student))).thenReturn(List.of(c));
    retained(c, c.coverageJson());
    when(issues.issue(any(), any(), eq(actor), eq(at)))
        .thenReturn(new PublicationWriteRepository.Published(10, at, 1, 1));
  }

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-006-05")
  @Tag("BR-RT-03")
  @Tag("BR-RM-55")
  void requestContainsOnlyIdentitiesAndReplayDoesNotRecalculateOrRepublish() {
    var request = UUID.randomUUID();
    var cache = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(inv -> Optional.ofNullable(cache.get()));
    doAnswer(
            inv -> {
              cache.set(inv.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    var handler = handler();
    var batch = ManageBillingIssueHandler.batchRevision(List.of(preview()));
    var first = handler.issue(actor, request, month, due, batch, Map.of(student, revision));
    assertThat(first.items())
        .singleElement()
        .satisfies(i -> {
          assertThat(i.amount()).isEqualTo(BigInteger.valueOf(100));
          assertThat(i.invoiceId()).isNotNull();
        });
    assertThat(handler.issue(actor, request, month, due, batch, Map.of(student, revision)))
        .isEqualTo(first);
    var order = inOrder(guards, selections, calculation, issues);
    order.verify(selections).read(month, Set.of(student));
    order.verify(calculation).admit(month, Set.of(student), Set.of(student));
    order.verify(guards).lock(Set.of(student));
    order.verify(selections).read(month, Set.of(student));
    order.verify(issues).issue(any(), any(), eq(actor), eq(at));
    verify(calculation, times(1)).admit(any(), any(), any());
    verify(issues, times(1)).issue(any(), any(), any(), any());
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void missingForeignDuplicateIncompleteOrChangedServerSourcesNeverIssue() {
    var valid = charge("{\"sourceRevision\":\"v1\"}", "{\"complete\":true}");
    var foreign =
        new MonthlyChargeAdmission.Calculation(
            UUID.randomUUID(),
            month,
            Instant.parse("2026-12-02T00:00:00Z"),
            List.of(),
            "{}",
            "{\"complete\":true}");
    var incomplete = charge("{\"sourceRevision\":\"v1\"}", "{\"complete\":false}");
    var changed = charge("{\"sourceRevision\":\"v2\"}", "{\"complete\":true}");
    for (var supplied :
        List.of(
            List.<MonthlyChargeAdmission.Calculation>of(),
            List.of(foreign),
            List.of(valid, valid),
            List.of(incomplete),
            List.of(changed))) {
      when(calculation.admit(month, Set.of(student), Set.of(student))).thenReturn(supplied);
      assertThatIllegalStateException().isThrownBy(this::issue);
    }
    when(calculation.admit(month, Set.of(student), Set.of(student)))
        .thenThrow(new IllegalStateException("Producer unavailable"));
    assertThatIllegalStateException().isThrownBy(this::issue).withMessage("Producer unavailable");
    verifyNoInteractions(issues);
    verify(requests, never()).complete(any(), anyString());
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-006-06")
  void completedObligationIsPreservedWithoutRequestingUnavailableSources() {
    var invoice = UUID.randomUUID();
    var originalDue = due.minusDays(2);
    var completed =
        new Selection(
            student,
            month,
            State.ISSUED,
            result,
            2,
            revision,
            invoice,
            BigInteger.valueOf(100),
            originalDue,
            at);
    when(selections.read(month, Set.of(student))).thenReturn(List.of(completed));
    var response =
        handler()
            .issue(
                actor,
                UUID.randomUUID(),
                month,
                due,
                ManageBillingIssueHandler.batchRevision(List.of(completed)),
                Map.of(student, revision));
    assertThat(response.items())
        .singleElement()
        .satisfies(i -> {
          assertThat(i.action()).isEqualTo(BillingIssuePolicy.Action.PRESERVE);
          assertThat(i.invoiceId()).isEqualTo(invoice);
          assertThat(i.dueDate()).isEqualTo(originalDue);
        });
    assertThat(response.ledgerRevision()).isNull();
    verifyNoInteractions(calculation, results, issues);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void missingTransactionStaleBatchAndInconsistentCoverageFailBeforePublication() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    assertThatIllegalStateException().isThrownBy(this::issue);
    verifyNoInteractions(guards, calculation, issues);
    TransactionSynchronizationManager.setActualTransactionActive(true);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler()
                .issue(actor, UUID.randomUUID(), month, due, "stale", Map.of(student, revision)));
    verifyNoInteractions(calculation, issues);
    var c = charge("{\"sourceRevision\":\"v1\"}", "{\"complete\":true}");
    retained(c, "{\"complete\":false}");
    assertThatIllegalStateException().isThrownBy(this::issue);
    verifyNoInteractions(issues);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void fullMonthCalculationCannotBeFutureDatedOrCapturedBeforeMonthEnd() {
    var actual = charge("{\"sourceRevision\":\"v1\"}", "{\"complete\":true}");
    for (var timestamp : List.of(at.plusSeconds(1), Instant.parse("2026-11-30T16:59:59Z"))) {
      var invalid =
          new MonthlyChargeAdmission.Calculation(
              student,
              month,
              timestamp,
              actual.lines(),
              actual.sourceBasisJson(),
              actual.coverageJson());
      when(calculation.admit(month, Set.of(student), Set.of(student))).thenReturn(List.of(invalid));
      assertThatIllegalStateException()
          .isThrownBy(this::issue)
          .withMessageContaining("calculation time");
    }
    verifyNoInteractions(issues);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("AC-S2-F15-006-04")
  @Tag("BR-RT-03")
  void housingRecheckRunsUnderTheGuardsAfterTheLastReadAndAFailureWritesNothing() {
    var order = inOrder(guards, calculation, issues);
    issue();
    order.verify(calculation).admit(month, Set.of(student), Set.of(student));
    order.verify(guards).lock(Set.of(student));
    order.verify(calculation).recheck(eq(month), argThat(c -> c.size() == 1));
    order.verify(issues).issue(any(), any(), eq(actor), eq(at));

    clearInvocations(issues, requests);
    doThrow(new IllegalStateException("Effective housing changed during issuance"))
        .when(calculation)
        .recheck(any(), any());
    assertThatIllegalStateException()
        .isThrownBy(this::issue)
        .withMessageContaining("Effective housing changed");
    verifyNoInteractions(issues);
    verify(requests, never()).complete(any(), anyString());
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void batchChangedDuringGuardedSourceAdmissionDoesNotPublish() {
    var changed =
        new Selection(
            student, month, State.PREVIEW, result, 2, UUID.randomUUID(), null, null, null, null);
    when(selections.read(month, Set.of(student))).thenReturn(List.of(preview()), List.of(changed));
    assertThatIllegalStateException()
        .isThrownBy(this::issue)
        .withMessageContaining("changed during source admission");
    verifyNoInteractions(issues);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("BR-RT-03")
  @Tag("AC-S2-F15-006-03")
  void dueDateIsCheckedAtIssuanceAfterWaitAcrossVietnamMidnight() {
    var clock = mock(Clock.class);
    when(clock.instant())
        .thenReturn(Instant.parse("2026-12-02T16:59:59Z"), Instant.parse("2026-12-02T17:00:00Z"));
    var handler =
        new ManageBillingIssueHandler(
            manager,
            clock,
            ZoneId.of("Asia/Ho_Chi_Minh"),
            requests,
            guards,
            selections,
            results,
            calculation,
            issues,
            JsonMapper.builder().build(),
            entry -> {});
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.issue(
                actor,
                UUID.randomUUID(),
                month,
                LocalDate.of(2026, 12, 2),
                ManageBillingIssueHandler.batchRevision(List.of(preview())),
                Map.of(student, revision)));
    verifyNoInteractions(issues);
  }
}
