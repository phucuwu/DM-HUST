package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageAdjustmentHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingIssueHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageBillingPrepareHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.MonthlyChargeAdmission;
import vn.edu.hust.dmhust.modules.finance.application.billing.MonthlyChargeBasis;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository.State;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.support.SharedPostgres;

class BillingIssueWriteRepositoryIT {
  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void utilityCorrectionDiscoveryUsesRoomKindAndExclusiveServiceMonthWithoutDuplicates()
      throws Exception {
    var f = setup();
    var base = positive(f);
    var l = base.lines().getFirst();
    var utilityLine =
        new BillingIssueRecord.Line(
            l.id(),
            l.roomId(),
            l.roomTypeId(),
            l.serviceMonth(),
            BillingIssueRecord.Kind.WATER,
            l.nights(),
            l.monthDays(),
            l.quantity(),
            l.exactBasisJson(),
            l.roundedAmount(),
            l.roundingRuleVersion(),
            l.assignmentRevision(),
            l.basisRefsJson(),
            null,
            "synthetic-reading",
            "synthetic-tariff");
    var secondUtilityLine =
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            l.roomId(),
            l.roomTypeId(),
            l.serviceMonth(),
            BillingIssueRecord.Kind.WATER,
            l.nights(),
            l.monthDays(),
            BigDecimal.ZERO,
            "{\"numerator\":0}",
            BigInteger.ZERO,
            l.roundingRuleVersion(),
            l.assignmentRevision(),
            l.basisRefsJson(),
            null,
            "synthetic-reading-2",
            "synthetic-tariff-2");
    var invoice =
        new BillingIssueRecord(
            base.invoiceId(),
            base.resultId(),
            base.basisRevisionId(),
            base.studentAccountId(),
            base.billingMonth(),
            base.dueDate(),
            base.originalTotal(),
            List.of(utilityLine, secondUtilityLine));
    f.tx.executeWithoutResult(s -> {
      guards(f);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(List.of(invoice), List.of(), f.actor, AT);
    });
    var repository = new UtilityCorrectionTargetReadRepositoryAdapter(f.named);
    f.tx.executeWithoutResult(s -> {
      var targets =
          repository.issuedTargets(
              Set.of(f.room),
              vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
              MONTH,
              MONTH.plusMonths(1));
      assertThat(targets).extracting("invoiceId").containsExactly(invoice.invoiceId());
      assertThat(
              repository.issuedTargets(
                  Set.of(f.room),
                  vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.ELECTRICITY,
                  MONTH,
                  MONTH.plusMonths(1)))
          .isEmpty();
      assertThat(
              repository.issuedTargets(
                  Set.of(f.room),
                  vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
                  MONTH.minusMonths(1),
                  MONTH))
          .isEmpty();
      assertThat(
              repository.issuedTargets(
                  Set.of(UUID.randomUUID()),
                  vn.edu.hust.dmhust.modules.finance.domain.Meter.Utility.WATER,
                  MONTH,
                  MONTH.plusMonths(1)))
          .isEmpty();
    });
  }

  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private static final LocalDate DUE = LocalDate.of(2026, 12, 15);

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-009-03")
  void previewBatchLocksEverySelectedResultBeforeItsSingleFinalPublication() throws Exception {
    var f = setup();
    var calls = new java.util.concurrent.atomic.AtomicInteger();
    var probe = new TransactionTemplate(f.manager);
    probe.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    PublicationWriteRepository checked =
        (postings, outcomes, at) -> {
          calls.incrementAndGet();
          assertThatThrownBy(() ->
                  probe.execute(s ->
                      f.jdbc.queryForObject(
                          "SELECT id FROM finance_month_result WHERE id=? FOR UPDATE NOWAIT",
                          UUID.class,
                          f.zero.id())))
              .isInstanceOf(org.springframework.dao.CannotAcquireLockException.class);
          return f.publication.publish(postings, outcomes, at);
        };
    var writes = new MonthResultWriteRepositoryAdapter(f.named, checked);
    var saved =
        f.tx.execute(s -> {
          guards(f);
          return writes.savePreviews(
              List.of(
                  new MonthResultWriteRepository.Preview(
                      f.charged.student(), MONTH, "{\"v\":2}", "{\"complete\":false}", null),
                  new MonthResultWriteRepository.Preview(
                      f.zero.student(), MONTH, "{\"v\":2}", "{\"complete\":false}", null)),
              f.actor,
              AT);
        });
    assertThat(saved).hasSize(2).allSatisfy(p -> assertThat(p.revision()).isEqualTo(2));
    assertThat(calls.get()).isEqualTo(1);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(1);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_ledger_event WHERE kind='RESULT_STATE_CHANGED'",
                Integer.class))
        .isEqualTo(2);
    assertThat(
            new FinanceReadinessChangeFeedAdapter(new OutcomeFeedReadRepositoryAdapter(f.named))
                .readAfter(0, 100)
                .events())
        .hasSize(2);
  }

  private ManageBillingIssueHandler.Outcome admittedCall(
      Setup f,
      ManageBillingIssueHandler handler,
      UUID request,
      String batch,
      Map<UUID, UUID> selected) {
    return f.tx.execute(s -> {
      f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR SHARE", f.actor);
      f.jdbc.queryForList(
          "SELECT account_id FROM student WHERE account_id IN (?,?) ORDER BY account_id FOR KEY SHARE",
          f.charged.student(),
          f.zero.student());
      return handler.issue(f.actor, request, MONTH, DUE, batch, selected);
    });
  }

  private ManageBillingPrepareHandler.Outcome preparedCall(
      Setup f, ManageBillingPrepareHandler handler, UUID request, Set<UUID> students) {
    return f.tx.execute(s -> {
      f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR SHARE", f.actor);
      f.jdbc.queryForList(
          "SELECT account_id FROM student WHERE account_id IN (?,?) ORDER BY account_id FOR KEY SHARE",
          f.charged.student(),
          f.zero.student());
      return handler.prepare(f.actor, request, MONTH, students);
    });
  }

  private void serverCalculation(
      Setup f,
      MonthlyChargeAdmission admission,
      Set<UUID> selected,
      List<MonthlyChargeAdmission.Calculation> calculations) {
    doAnswer(
            inv -> {
              new FinanceBillingGuardAdapter(f.named).lock(selected);
              return calculations;
            })
        .when(admission)
        .admit(MONTH, selected, selected);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F15-006-06")
  @Tag("AC-S2-F15-009-03")
  @Tag("BR-RT-03")
  @Tag("BR-RM-55")
  @Tag("BR-S2-NOT-01")
  @Tag("AC-S2-F15-010-01")
  void serverCalculatedIssueRollsBackReplaysAndSerializesDuplicateRequests() throws Exception {
    var f = setup();
    var json = JsonMapper.builder().build();
    var basis = new MonthlyChargeBasis(json);
    var positive =
        new MonthlyChargeAdmission.Calculation(
            f.charged.student(),
            MONTH,
            AT,
            positive(f).lines(),
            "{\"sourceRevision\":\"synthetic-v1\"}",
            "{\"complete\":true}");
    var zero =
        new MonthlyChargeAdmission.Calculation(
            f.zero.student(),
            MONTH,
            AT,
            List.of(),
            "{\"sourceRevision\":\"synthetic-zero-v1\"}",
            "{\"complete\":true}");
    var all = Set.of(f.charged.student(), f.zero.student());
    var selections = new BillingIssueSelectionReadRepositoryAdapter(f.named);
    var admission = mock(MonthlyChargeAdmission.class);
    serverCalculation(f, admission, all, List.of(positive, zero));
    var preparer =
        new ManageBillingPrepareHandler(
            f.manager,
            Clock.fixed(AT, ZoneOffset.UTC),
            ZoneId.of("Asia/Ho_Chi_Minh"),
            new RequestWriteRepositoryAdapter(f.named, json),
            selections,
            admission,
            new FinanceBillingGuardAdapter(f.named),
            new MonthResultWriteRepositoryAdapter(f.named, f.publication),
            new BillingBatchWriteRepositoryAdapter(f.named),
            json);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              preparedCall(f, preparer, UUID.randomUUID(), all);
              throw new IllegalStateException("Injected caller failure after preparation");
            }));
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_month_result_revision", Integer.class))
        .isEqualTo(2);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE operation='BILLING_ISSUE_ADMITTED_V1'",
                Integer.class))
        .isZero();
    var prepareRequest = UUID.randomUUID();
    var prepareStart = new java.util.concurrent.CountDownLatch(1);
    ManageBillingPrepareHandler.Outcome prepared;
    try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var first =
          executor.submit(() -> {
            prepareStart.await();
            return preparedCall(f, preparer, prepareRequest, all);
          });
      var second =
          executor.submit(() -> {
            prepareStart.await();
            return preparedCall(f, preparer, prepareRequest, all);
          });
      prepareStart.countDown();
      prepared = first.get(15, java.util.concurrent.TimeUnit.SECONDS);
      assertThat(second.get(15, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(prepared);
    }
    assertThat(preparedCall(f, preparer, prepareRequest, all)).isEqualTo(prepared);
    var selected = new HashMap<UUID, UUID>();
    for (var row : prepared.results())
      selected.put(row.studentAccountId(), row.currentRevisionId());
    var batch = prepared.batchRevision();
    // C command/persistence integration only; the source capability is a test fixture, not a
    // production D adapter.
    // The list is not transactional: it also keeps the entries of rolled-back attempts, so it is
    // cleared before the committed issuance it checks.
    var issueAudit = new java.util.concurrent.CopyOnWriteArrayList<AuditEntry>();
    java.util.function.Function<java.util.function.Consumer<AuditEntry>, ManageBillingIssueHandler>
        issuer =
            audit ->
                new ManageBillingIssueHandler(
                    f.manager,
                    Clock.fixed(AT, ZoneOffset.UTC),
                    ZoneId.of("Asia/Ho_Chi_Minh"),
                    new RequestWriteRepositoryAdapter(f.named, json),
                    new FinanceBillingGuardAdapter(f.named),
                    selections,
                    new MonthResultReadRepositoryAdapter(f.named),
                    admission,
                    new BillingIssueWriteRepositoryAdapter(f.named, f.publication),
                    json,
                    audit);
    var handler = issuer.apply(issueAudit::add);
    assertThatThrownBy(() -> handler.issue(f.actor, UUID.randomUUID(), MONTH, DUE, batch, selected))
        .isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
    var incomplete =
        new MonthlyChargeAdmission.Calculation(
            positive.studentId(),
            MONTH,
            AT,
            positive.lines(),
            positive.sourceBasisJson(),
            "{\"complete\":false}");
    serverCalculation(f, admission, selected.keySet(), List.of(incomplete, zero));
    assertThatIllegalStateException()
        .isThrownBy(() -> admittedCall(f, handler, UUID.randomUUID(), batch, selected))
        .withMessageContaining("BATCH_NOT_READY");
    var changed =
        new MonthlyChargeAdmission.Calculation(
            positive.studentId(),
            MONTH,
            AT,
            positive.lines(),
            "{\"sourceRevision\":\"synthetic-v2\"}",
            positive.coverageJson());
    serverCalculation(f, admission, selected.keySet(), List.of(changed, zero));
    assertThatIllegalStateException()
        .isThrownBy(() -> admittedCall(f, handler, UUID.randomUUID(), batch, selected))
        .withMessageContaining("STALE_PREVIEW");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE operation='BILLING_ISSUE_ADMITTED_V1'",
                Integer.class))
        .isZero();
    serverCalculation(f, admission, selected.keySet(), List.of(positive, zero));
    var fence =
        f.jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
    var retainedOutcomes =
        f.jdbc.queryForObject("SELECT count(*) FROM finance_outcome", Long.class);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              admittedCall(f, handler, UUID.randomUUID(), batch, selected);
              throw new IllegalStateException("Injected caller failure after admitted issue");
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE operation='BILLING_ISSUE_ADMITTED_V1'",
                Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(fence);
    assertThat(f.jdbc.queryForList("SELECT state FROM finance_month_result", String.class))
        .containsOnly("PREVIEW");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice_line", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_outcome", Long.class))
        .isEqualTo(retainedOutcomes);
    var request = UUID.randomUUID();
    var auditDown =
        issuer.apply(entry -> {
          throw new IllegalStateException("Synthetic audit store failure");
        });
    assertThatIllegalStateException()
        .isThrownBy(() -> admittedCall(f, auditDown, request, batch, selected))
        .withMessage("Synthetic audit store failure");
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE operation='BILLING_ISSUE_ADMITTED_V1'",
                Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(fence);
    assertThat(f.jdbc.queryForList("SELECT state FROM finance_month_result", String.class))
        .containsOnly("PREVIEW");
    issueAudit.clear();
    var start = new java.util.concurrent.CountDownLatch(1);
    ManageBillingIssueHandler.Outcome issued;
    try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var first =
          executor.submit(() -> {
            start.await();
            return admittedCall(f, handler, request, batch, selected);
          });
      var second =
          executor.submit(() -> {
            start.await();
            return admittedCall(f, handler, request, batch, selected);
          });
      start.countDown();
      issued = first.get(15, java.util.concurrent.TimeUnit.SECONDS);
      assertThat(second.get(15, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(issued);
    }
    assertThat(admittedCall(f, handler, request, batch, selected)).isEqualTo(issued);
    // One entry per committed invoice and no-charge result; the duplicate and replay add none.
    var invoiceItem =
        issued.items().stream()
            .filter(i -> i.studentId().equals(f.charged.student()))
            .findFirst()
            .orElseThrow();
    var zeroItem =
        issued.items().stream()
            .filter(i -> i.studentId().equals(f.zero.student()))
            .findFirst()
            .orElseThrow();
    assertThat(issueAudit)
        .extracting(AuditEntry::eventType)
        .containsExactlyInAnyOrder("INVOICE_ISSUED", "MONTH_RESULT_NO_CHARGE");
    var monthStart = MONTH.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
    assertThat(issueAudit)
        .allSatisfy(entry -> {
          assertThat(entry.actorAccountId()).isEqualTo(f.actor);
          assertThat(entry.context().domain()).isEqualTo("FINANCE");
          assertThat(entry.context().actorRole()).isEqualTo("FINANCE_STAFF");
          assertThat(entry.context().effectiveAt()).isEqualTo(monthStart);
          assertThat(entry.reason()).isNull();
          assertThat(entry.newValues())
              .containsEntry("billingMonth", MONTH.toString())
              .containsEntry("ledgerRevision", issued.ledgerRevision());
        });
    var invoiceEntry =
        issueAudit.stream().filter(e -> e.eventType().equals("INVOICE_ISSUED")).findFirst().get();
    assertThat(invoiceEntry.targetType()).isEqualTo("INVOICE");
    assertThat(invoiceEntry.targetId()).isEqualTo(invoiceItem.invoiceId().toString());
    assertThat(invoiceEntry.newValues())
        .containsEntry("resultId", invoiceItem.resultId().toString())
        .containsEntry("studentAccountId", f.charged.student().toString())
        .containsEntry("originalTotal", invoiceItem.amount().toString())
        .containsEntry("dueDate", DUE.toString())
        .containsEntry("basisRevision", selected.get(f.charged.student()).toString());
    var zeroEntry =
        issueAudit.stream()
            .filter(e -> e.eventType().equals("MONTH_RESULT_NO_CHARGE"))
            .findFirst()
            .get();
    assertThat(zeroEntry.targetType()).isEqualTo("MONTH_RESULT");
    assertThat(zeroEntry.targetId()).isEqualTo(zeroItem.resultId().toString());
    assertThat(zeroEntry.newValues())
        .containsEntry("studentAccountId", f.zero.student().toString())
        .containsEntry("basisRevision", selected.get(f.zero.student()).toString());
    assertThat(issued.items())
        .extracting(ManageBillingIssueHandler.Item::action)
        .containsExactlyInAnyOrder(
            vn.edu.hust.dmhust.modules.finance.domain.BillingIssuePolicy.Action.ISSUE,
            vn.edu.hust.dmhust.modules.finance.domain.BillingIssuePolicy.Action.NO_CHARGE);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isEqualTo(1);
    var notices =
        new FinancialOutcomeFeedAdapter(new OutcomeFeedReadRepositoryAdapter(f.named))
            .readAfter(0, 100);
    assertThat(notices.events())
        .singleElement()
        .satisfies(event -> {
          assertThat(event.kind()).isEqualTo("INVOICE_ISSUED");
          assertThat(event.studentAccountId()).isEqualTo(f.charged.student());
          assertThat(event.recordType()).isEqualTo("INVOICE");
          assertThat(event.recordRef())
              .isEqualTo(
                  issued.items().stream()
                      .filter(i -> i.studentId().equals(f.charged.student()))
                      .findFirst()
                      .orElseThrow()
                      .invoiceId()
                      .toString());
        });
    assertThat(notices.highestPosition()).isEqualTo(1);
    var readiness =
        new FinanceReadinessChangeFeedAdapter(new OutcomeFeedReadRepositoryAdapter(f.named))
            .readAfter(2, 100);
    assertThat(readiness.events())
        .extracting(vn.edu.hust.dmhust.modules.finance.contract.ReadinessEvent::studentAccountId)
        .containsExactlyInAnyOrder(f.charged.student(), f.zero.student());
    assertThat(readiness.events())
        .allSatisfy(
            event -> assertThat(event.financeRevision()).isEqualTo(issued.ledgerRevision()));
    assertThat(readiness.highestPosition()).isEqualTo(4);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_ledger_event WHERE kind IN ('ORIGINAL','NO_CHARGE_RESULT')",
                Integer.class))
        .isEqualTo(2);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(DISTINCT ledger_revision) FROM finance_ledger_event WHERE kind IN ('ORIGINAL','NO_CHARGE_RESULT')",
                Integer.class))
        .isEqualTo(1);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(
                s -> handler.issue(f.actor, request, MONTH, DUE.plusDays(1), batch, selected)))
        .withMessage("IDEMPOTENCY_CONFLICT");
    assertThat(preparedCall(f, preparer, prepareRequest, all)).isEqualTo(prepared);
    doThrow(new IllegalStateException("Source producer unavailable"))
        .when(admission)
        .admit(any(), any(), any());
    var beforePreserve =
        f.jdbc.queryForObject(
            "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
    var preserved = preparedCall(f, preparer, UUID.randomUUID(), all);
    assertThat(preserved.results()).allSatisfy(v -> assertThat(v.preservedCompleted()).isTrue());
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(beforePreserve);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("AC-S2-F15-006-05")
  @Tag("BR-RT-03")
  void linkedAdjustmentCommandReplaysRollsBackAndPreservesHistoricalBalance() throws Exception {
    var f = setup();
    var original = positive(f);
    f.tx.executeWithoutResult(s -> {
      guards(f);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(List.of(original), List.of(), f.actor, AT);
    });
    var evidence = UUID.randomUUID();
    var origin = UUID.randomUUID();
    f.tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(f.named)
          .store(
              FinanceEvidence.create(
                  evidence,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic retained correction".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                  f.actor,
                  AT.plusSeconds(1)));
      new SourceCorrectionWriteRepositoryAdapter(f.named)
          .insert(
              new SourceCorrection(
                  origin,
                  "TARIFF",
                  UUID.randomUUID(),
                  "1",
                  "2",
                  evidence,
                  "Synthetic source correction",
                  f.actor,
                  AT.plusSeconds(2)));
    });
    var json = JsonMapper.builder().build();
    var balances =
        new PostedBalanceReadRepositoryAdapter(
            f.named, Clock.fixed(AT.plusSeconds(60), ZoneOffset.UTC));
    var handler =
        new ManageAdjustmentHandler(
            f.manager,
            Clock.fixed(AT.plusSeconds(30), ZoneOffset.UTC),
            new RequestWriteRepositoryAdapter(f.named, json),
            new SourceCorrectionReadRepositoryAdapter(f.named),
            new InvoiceReadRepositoryAdapter(f.named),
            new FinanceBillingGuardAdapter(f.named),
            new InvoiceWriteRepositoryAdapter(f.named),
            balances,
            f.publication,
            new AdjustmentWriteRepositoryAdapter(f.named),
            json,
            entry -> {});
    var request = UUID.randomUUID();
    var outcome =
        f.tx.execute(s ->
            handler.adjust(
                f.actor,
                request,
                original.invoiceId(),
                origin,
                BigInteger.valueOf(80),
                "Correct retained charges"));
    assertThat(outcome.adjustments())
        .singleElement()
        .satisfies(a -> {
          assertThat(a.amount()).isEqualTo(BigInteger.valueOf(-20));
          assertThat(a.invoiceId()).isEqualTo(original.invoiceId());
          assertThat(a.sourceCorrectionId()).isEqualTo(origin);
        });
    var replay =
        f.tx.execute(s ->
            handler.adjust(
                f.actor,
                request,
                original.invoiceId(),
                origin,
                BigInteger.valueOf(80),
                "Correct retained charges"));
    assertThat(replay).isEqualTo(outcome);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_adjustment", Integer.class))
        .isEqualTo(1);
    var old =
        balances.read(
            balances.capture(AT.plusSeconds(10)),
            BalanceFilter.all(),
            Optional.empty(),
            100,
            Optional.empty());
    var current =
        balances.read(
            balances.capture(AT.plusSeconds(60)),
            BalanceFilter.all(),
            Optional.empty(),
            100,
            Optional.empty());
    assertThat(old.rows())
        .singleElement()
        .satisfies(row -> assertThat(row.adjustedCharges()).isEqualTo(BigInteger.valueOf(100)));
    assertThat(current.rows())
        .singleElement()
        .satisfies(row -> assertThat(row.adjustedCharges()).isEqualTo(BigInteger.valueOf(80)));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s ->
                handler.adjust(
                    f.actor,
                    request,
                    original.invoiceId(),
                    origin,
                    BigInteger.valueOf(70),
                    "Changed request")))
        .withMessage("IDEMPOTENCY_CONFLICT");
    var nextOrigin = UUID.randomUUID();
    f.tx.executeWithoutResult(s ->
        new SourceCorrectionWriteRepositoryAdapter(f.named)
            .insert(
                new SourceCorrection(
                    nextOrigin,
                    "TARIFF",
                    UUID.randomUUID(),
                    "2",
                    "3",
                    evidence,
                    "Second synthetic source correction",
                    f.actor,
                    AT.plusSeconds(3))));
    var failedRequest = UUID.randomUUID();
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              handler.adjust(
                  f.actor,
                  failedRequest,
                  original.invoiceId(),
                  nextOrigin,
                  BigInteger.valueOf(70),
                  "Rollback correction");
              throw new IllegalStateException("Injected caller failure");
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_adjustment", Integer.class))
        .isEqualTo(1);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_ledger_event WHERE kind='ADJUSTMENT'", Integer.class))
        .isEqualTo(1);
    var retried =
        f.tx.execute(s ->
            handler.adjust(
                f.actor,
                failedRequest,
                original.invoiceId(),
                nextOrigin,
                BigInteger.valueOf(70),
                "Rollback correction"));
    assertThat(retried.adjustments())
        .singleElement()
        .satisfies(a -> assertThat(a.amount()).isEqualTo(BigInteger.valueOf(-10)));
    assertThat(
            f.jdbc.queryForObject(
                "SELECT original_total FROM finance_invoice WHERE id=?",
                BigDecimal.class,
                original.invoiceId()))
        .isEqualByComparingTo("100");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT due_date FROM finance_invoice WHERE id=?",
                LocalDate.class,
                original.invoiceId()))
        .isEqualTo(DUE);
  }

  private record Result(UUID id, UUID basis, UUID student) {}

  private record Setup(
      JdbcTemplate jdbc,
      NamedParameterJdbcTemplate named,
      DataSourceTransactionManager manager,
      TransactionTemplate tx,
      UUID actor,
      UUID room,
      UUID type,
      Result charged,
      Result zero,
      PublicationWriteRepositoryAdapter publication) {}

  private Setup setup() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var named = new NamedParameterJdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var tx = new TransactionTemplate(manager);
    var actor = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Synthetic Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var housing = new HousingFixtures(jdbc);
    var type = housing.roomType(1, LocalDate.of(2026, 1, 1));
    var room = housing.room(housing.building(1), "101", type, LocalDate.of(2026, 1, 1));
    var first = preview(jdbc, tx, actor);
    var second = preview(jdbc, tx, actor);
    return new Setup(
        jdbc,
        named,
        manager,
        tx,
        actor,
        room,
        type.id(),
        first,
        second,
        new PublicationWriteRepositoryAdapter(named));
  }

  private Result preview(JdbcTemplate jdbc, TransactionTemplate tx, UUID actor) {
    var student = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        student,
        student + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,?,'Synthetic issue','PENDING',now(),now(),now())",
        student,
        student.toString().replace("-", "").substring(0, 20));
    var id = UUID.randomUUID();
    var basis = UUID.randomUUID();
    tx.executeWithoutResult(s -> {
      jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'PREVIEW',?)",
          id,
          student,
          MONTH,
          basis);
      jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'PREVIEW','{\"v\":1}','{\"complete\":true}',?,?)",
          basis,
          id,
          Timestamp.from(AT.minusSeconds(60)),
          actor);
    });
    return new Result(id, basis, student);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void everySavedPreviewRevisionPublishesAnAtomicZeroAmountStateEvent() throws Exception {
    var f = setup();
    var writes = new MonthResultWriteRepositoryAdapter(f.named(), f.publication());
    var month = MONTH.plusMonths(1);
    var created =
        f.tx()
            .execute(s ->
                writes.savePreview(
                    f.charged().student(),
                    month,
                    "{\"basis\":1}",
                    "{\"complete\":false}",
                    null,
                    f.actor(),
                    AT));
    var updated =
        f.tx()
            .execute(s ->
                writes.savePreview(
                    f.charged().student(),
                    month,
                    "{\"basis\":2}",
                    "{\"complete\":true}",
                    null,
                    f.actor(),
                    AT.plusSeconds(1)));
    assertThat(created.revision()).isEqualTo(1L);
    assertThat(updated.revision()).isEqualTo(2L);
    assertThat(updated.resultId()).isEqualTo(created.resultId());
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx()
                .execute(s ->
                    writes.savePreview(
                        f.charged().student(),
                        month,
                        "{\"basis\":3}",
                        "{\"complete\":true}",
                        null,
                        f.actor(),
                        AT.minusSeconds(1))));
    assertThat(
            f.jdbc()
                .queryForObject(
                    "SELECT COUNT(*) FROM finance_ledger_event WHERE kind='RESULT_STATE_CHANGED' AND source_id IN (?,?)",
                    Long.class,
                    created.currentRevisionId(),
                    updated.currentRevisionId()))
        .isEqualTo(2L);
    assertThat(
            f.jdbc()
                .queryForObject(
                    "SELECT COALESCE(SUM(signed_amount),0) FROM finance_ledger_event WHERE source_id IN (?,?)",
                    BigDecimal.class,
                    created.currentRevisionId(),
                    updated.currentRevisionId()))
        .isZero();
    assertThat(
            f.jdbc()
                .queryForObject(
                    "SELECT COUNT(*) FROM finance_month_result_revision WHERE result_id=?",
                    Long.class,
                    created.resultId()))
        .isEqualTo(2L);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void failedPreviewPublicationRollsBackResultAndRevision() throws Exception {
    var f = setup();
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s ->
                new MonthResultWriteRepositoryAdapter(f.named(), f.publication())
                    .savePreview(
                        f.charged().student(),
                        MONTH,
                        "{\"basis\":1}",
                        "{\"complete\":false}",
                        UUID.randomUUID(),
                        f.actor(),
                        AT)));
    assertThat(
            f.jdbc()
                .queryForObject(
                    "SELECT revision FROM finance_month_result WHERE id=?",
                    Long.class,
                    f.charged().id()))
        .isEqualTo(1L);
    var publication = mock(PublicationWriteRepository.class);
    when(publication.publish(anyList(), anyList(), any()))
        .thenThrow(new IllegalStateException("publication unavailable"));
    var writes = new MonthResultWriteRepositoryAdapter(f.named(), publication);
    var month = MONTH.plusMonths(2);
    assertThatThrownBy(() ->
            f.tx()
                .execute(s ->
                    writes.savePreview(
                        f.charged().student(),
                        month,
                        "{\"basis\":1}",
                        "{\"complete\":false}",
                        null,
                        f.actor(),
                        AT)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("publication unavailable");
    assertThat(
            f.jdbc()
                .queryForObject(
                    "SELECT COUNT(*) FROM finance_month_result WHERE student_account_id=? AND billing_month=?",
                    Long.class,
                    f.charged().student(),
                    month))
        .isZero();
    var before =
        new MonthResultReadRepositoryAdapter(f.named()).find(f.charged().id()).orElseThrow();
    assertThatThrownBy(() ->
            f.tx()
                .execute(s ->
                    writes.savePreview(
                        f.charged().student(),
                        MONTH,
                        "{\"changed\":true}",
                        "{\"complete\":false}",
                        null,
                        f.actor(),
                        AT)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("publication unavailable");
    var after =
        new MonthResultReadRepositoryAdapter(f.named()).find(f.charged().id()).orElseThrow();
    assertThat(after).isEqualTo(before);
    assertThat(
            f.jdbc()
                .queryForObject(
                    "SELECT COUNT(*) FROM finance_month_result_revision WHERE result_id=?",
                    Long.class,
                    f.charged().id()))
        .isEqualTo(1L);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void reopenRejectsRecordingBeforeCompletedRevision() throws Exception {
    var f = setup();
    var evidence = UUID.randomUUID();
    var origin = UUID.randomUUID();
    f.tx.executeWithoutResult(s -> {
      new EvidenceWriteRepositoryAdapter(f.named)
          .store(
              vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence.create(
                  evidence,
                  vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  "Synthetic corrected observation"
                      .getBytes(java.nio.charset.StandardCharsets.UTF_8),
                  f.actor,
                  AT));
      new SourceCorrectionWriteRepositoryAdapter(f.named)
          .insert(
              new vn.edu.hust.dmhust.modules.finance.domain.SourceCorrection(
                  origin,
                  "READING",
                  UUID.randomUUID(),
                  "1",
                  "2",
                  evidence,
                  "Synthetic retained correction",
                  f.actor,
                  AT));
      guards(f);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(List.of(), List.of(zero(f)), f.actor, AT.plusSeconds(500));
    });
    var writes = new MonthResultWriteRepositoryAdapter(f.named, f.publication);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              guards(f);
              return writes.reopen(
                  f.zero.id(),
                  2L,
                  origin,
                  "{}",
                  "{\"complete\":false}",
                  f.actor,
                  AT.plusSeconds(450));
            }));
    assertThat(
            new MonthResultReadRepositoryAdapter(f.named).find(f.zero.id()).orElseThrow().state())
        .isEqualTo("NO_CHARGE");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT COUNT(*) FROM finance_month_result_revision WHERE result_id=?",
                Long.class,
                f.zero.id()))
        .isEqualTo(2L);
  }

  private BillingIssueRecord positive(Setup f) {
    return new BillingIssueRecord(
        UUID.randomUUID(),
        f.charged.id(),
        f.charged.basis(),
        f.charged.student(),
        MONTH,
        DUE,
        BigInteger.valueOf(100),
        List.of(
            new BillingIssueRecord.Line(
                UUID.randomUUID(),
                f.room,
                f.type,
                MONTH,
                BillingIssueRecord.Kind.RENT,
                1,
                30,
                BigDecimal.ONE,
                "{\"numerator\":100}",
                BigInteger.valueOf(100),
                "F15-VND-HALF-UP-LARGEST-REMAINDER-v1",
                "synthetic-assignment-revision",
                "{\"source\":\"synthetic\"}",
                "synthetic-rent-revision",
                null,
                null)));
  }

  private BillingIssueWriteRepository.ZeroResult zero(Setup f) {
    return new BillingIssueWriteRepository.ZeroResult(
        f.zero.id(), f.zero.basis(), f.zero.student(), MONTH);
  }

  private void guards(Setup f) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
    new FinanceBillingGuardAdapter(f.named).lock(Set.of(f.charged.student(), f.zero.student()));
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void selectedMonthReadSeparatesMissingPreviewIssuedAndNoCharge() throws Exception {
    var f = setup();
    var missing = UUID.randomUUID();
    var reader = new BillingIssueSelectionReadRepositoryAdapter(f.named);
    var before = reader.read(MONTH, Set.of(f.charged.student(), f.zero.student(), missing));
    assertThat(before).hasSize(3);
    assertThat(before)
        .filteredOn(item -> item.studentAccountId().equals(missing))
        .singleElement()
        .satisfies(item -> {
          assertThat(item.state()).isEqualTo(State.MISSING);
          assertThat(item.originalTotal()).isNull();
        });
    assertThat(before)
        .filteredOn(item -> item.studentAccountId().equals(f.charged.student()))
        .singleElement()
        .satisfies(item -> {
          assertThat(item.state()).isEqualTo(State.PREVIEW);
          assertThat(item.basisRevisionId()).isEqualTo(f.charged.basis());
        });
    var original = positive(f);
    f.tx.executeWithoutResult(s -> {
      guards(f);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(List.of(original), List.of(zero(f)), f.actor, AT);
    });
    var after = reader.read(MONTH, Set.of(f.charged.student(), f.zero.student(), missing));
    assertThat(after)
        .filteredOn(item -> item.studentAccountId().equals(f.charged.student()))
        .singleElement()
        .satisfies(item -> {
          assertThat(item.state()).isEqualTo(State.ISSUED);
          assertThat(item.invoiceId()).isEqualTo(original.invoiceId());
          assertThat(item.originalTotal()).isEqualTo(BigInteger.valueOf(100));
          assertThat(item.originalDueDate()).isEqualTo(DUE);
        });
    assertThat(after)
        .filteredOn(item -> item.studentAccountId().equals(f.zero.student()))
        .singleElement()
        .satisfies(item -> {
          assertThat(item.state()).isEqualTo(State.NO_CHARGE);
          assertThat(item.invoiceId()).isNull();
          assertThat(item.originalTotal()).isNull();
        });
    assertThat(after)
        .filteredOn(item -> item.studentAccountId().equals(missing))
        .singleElement()
        .extracting(item -> item.state())
        .isEqualTo(State.MISSING);
  }

  @Test
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void correctedPreviewRetainsTheImmutableOriginalInvoice() throws Exception {
    var f = setup();
    var original = positive(f);
    f.tx.executeWithoutResult(s -> {
      guards(f);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(List.of(original), List.of(), f.actor, AT);
    });
    var reopened = UUID.randomUUID();
    f.tx.executeWithoutResult(s -> {
      f.jdbc.update(
          "UPDATE finance_month_result SET state='PREVIEW',revision=revision+1,current_revision_id=? WHERE id=? AND state='ISSUED'",
          reopened,
          f.charged.id());
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) SELECT ?,id,revision,'PREVIEW','{\"correction\":true}'::jsonb,'{\"complete\":false}'::jsonb,?,? FROM finance_month_result WHERE id=?",
          reopened,
          Timestamp.from(AT.plusSeconds(1)),
          f.actor,
          f.charged.id());
      f.publication.publish(
          List.of(
              new PublicationWriteRepository.Posting(
                  UUID.randomUUID(),
                  null,
                  PublicationWriteRepository.Kind.RESULT_STATE_CHANGED,
                  BigInteger.ZERO,
                  reopened,
                  f.actor)),
          List.of(),
          AT.plusSeconds(1));
    });
    var selection =
        new BillingIssueSelectionReadRepositoryAdapter(f.named)
            .read(MONTH, Set.of(f.charged.student()))
            .getFirst();
    assertThat(selection.state()).isEqualTo(State.PREVIEW);
    assertThat(selection.basisRevisionId()).isEqualTo(reopened);
    assertThat(selection.invoiceId()).isEqualTo(original.invoiceId());
    assertThat(selection.originalTotal()).isEqualTo(original.originalTotal());
    assertThat(selection.originalDueDate()).isEqualTo(DUE);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void monthResultReadKeepsOriginalAndPagesImmutableRevisions() throws Exception {
    var f = setup();
    var original = positive(f);
    var reader = new MonthResultReadRepositoryAdapter(f.named);
    var preview = reader.find(f.charged.id()).orElseThrow();
    assertThat(preview.state()).isEqualTo("PREVIEW");
    assertThat(preview.currentRevision().id()).isEqualTo(f.charged.basis());
    assertThat(preview.historyCount()).isEqualTo(1);
    assertThat(preview.originalInvoiceId()).isEmpty();
    f.tx.executeWithoutResult(s -> {
      guards(f);
      new BillingIssueWriteRepositoryAdapter(f.named, f.publication)
          .issue(List.of(original), List.of(), f.actor, AT);
    });
    var issued = reader.find(f.charged.id()).orElseThrow();
    assertThat(issued.state()).isEqualTo("ISSUED");
    assertThat(issued.originalInvoiceId()).contains(original.invoiceId());
    assertThat(issued.historyCount()).isEqualTo(2);
    assertThat(issued.currentRevision().revision()).isEqualTo(2);
    var first = reader.history(f.charged.id(), 0, 1).orElseThrow();
    var second = reader.history(f.charged.id(), 1, 1).orElseThrow();
    assertThat(first.total()).isEqualTo(2);
    assertThat(first.revisions()).extracting("revision").containsExactly(1L);
    assertThat(second.revisions()).extracting("revision").containsExactly(2L);
    assertThat(reader.history(f.charged.id(), 2, 1).orElseThrow().revisions()).isEmpty();
    assertThat(reader.find(UUID.randomUUID())).isEmpty();
    assertThat(reader.history(UUID.randomUUID(), 0, 20)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-006-06")
  void positiveAndZeroResultsPostAtomicallyAndRerunCannotRewriteTheOriginal() throws Exception {
    var f = setup();
    var original = positive(f);
    var writer = new BillingIssueWriteRepositoryAdapter(f.named, f.publication);
    assertThatIllegalStateException()
        .isThrownBy(() -> writer.issue(List.of(original), List.of(zero(f)), f.actor, AT));
    var posted =
        f.tx.execute(s -> {
          guards(f);
          return writer.issue(List.of(original), List.of(zero(f)), f.actor, AT);
        });
    assertThat(posted.revision()).isPositive();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isEqualTo(1);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice_line", Integer.class))
        .isEqualTo(1);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT issued_ledger_revision FROM finance_invoice WHERE id=?",
                Long.class,
                original.invoiceId()))
        .isEqualTo(posted.revision());
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isEqualTo(2);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?", String.class, f.charged.id()))
        .isEqualTo("ISSUED");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?", String.class, f.zero.id()))
        .isEqualTo("NO_CHARGE");
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              guards(f);
              return writer.issue(List.of(original), List.of(zero(f)), f.actor, AT);
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isEqualTo(1);
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isEqualTo(2);
    var previews = new MonthResultWriteRepositoryAdapter(f.named, f.publication);
    for (var completed : List.of(f.charged, f.zero)) {
      var before = new MonthResultReadRepositoryAdapter(f.named).find(completed.id()).orElseThrow();
      var preserved =
          f.tx.execute(s -> {
            guards(f);
            return previews.savePreview(
                completed.student(),
                MONTH,
                "{\"replacement\":true}",
                "{\"complete\":false}",
                null,
                f.actor,
                AT.plusSeconds(1));
          });
      assertThat(preserved.preservedCompleted()).isTrue();
      assertThat(preserved.currentRevisionId()).isEqualTo(before.currentRevision().id());
      assertThat(new MonthResultReadRepositoryAdapter(f.named).find(completed.id()).orElseThrow())
          .isEqualTo(before);
    }
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void callerFailureRollsBackAllNewResultsLinesLedgerAndFence() throws Exception {
    var f = setup();
    var original = positive(f);
    var writer = new BillingIssueWriteRepositoryAdapter(f.named, f.publication);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.executeWithoutResult(s -> {
              guards(f);
              writer.issue(List.of(original), List.of(zero(f)), f.actor, AT);
              throw new IllegalStateException("Injected caller failure");
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice_line", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isZero();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?", String.class, f.charged.id()))
        .isEqualTo("PREVIEW");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?", String.class, f.zero.id()))
        .isEqualTo("PREVIEW");
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void competingPublicationInvalidatesForecastAndRollsBackOnlyThisIssueBatch() throws Exception {
    var f = setup();
    var other = new TransactionTemplate(f.manager);
    other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    PublicationWriteRepository competing =
        (postings, outcomes, at) -> {
          other.executeWithoutResult(s ->
              f.publication.publish(
                  List.of(
                      new PublicationWriteRepository.Posting(
                          UUID.randomUUID(),
                          null,
                          PublicationWriteRepository.Kind.NO_CHARGE_RESULT,
                          BigInteger.ZERO,
                          UUID.randomUUID(),
                          f.actor)),
                  List.of(),
                  at));
          return f.publication.publish(postings, outcomes, at);
        };
    var writer = new BillingIssueWriteRepositoryAdapter(f.named, competing);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            f.tx.execute(s -> {
              guards(f);
              return writer.issue(List.of(positive(f)), List.of(zero(f)), f.actor, AT);
            }));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isEqualTo(1);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(1);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?", String.class, f.charged.id()))
        .isEqualTo("PREVIEW");
  }
}
