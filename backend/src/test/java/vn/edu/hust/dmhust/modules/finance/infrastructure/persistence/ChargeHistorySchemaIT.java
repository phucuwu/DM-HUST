package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.SharedPostgres;

class ChargeHistorySchemaIT {
  @Test
  @Tag("AC-S2-F15-006-06")
  @Tag("AC-S2-F15-009-03")
  void outcomeFeedsSeparateStreamsAndRefuseMissingCommittedEntries() throws Exception {
    var f = fixture();
    var publisher = publisher(f);
    var read =
        new vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter
            .OutcomeFeedReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
    var notice =
        vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository.Stream
            .NOTICE;
    var readiness =
        vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository.Stream
            .READINESS;
    f.tx.executeWithoutResult(s -> {
      lockParents(f);
      publisher.publish(
          List.of(),
          List.of(
              signal(f, Stream.NOTICE),
              signal(f, Stream.READINESS),
              signal(f, Stream.INTERNAL),
              signal(f, Stream.NOTICE),
              signal(f, Stream.NOTICE)),
          java.time.Instant.parse("2026-12-01T00:00:00Z"));
    });
    var first = read.readAfter(notice, 0, 1);
    assertThat(first.events()).hasSize(1);
    assertThat(first.highestPosition()).isOne();
    var rest = read.readAfter(notice, first.highestPosition(), 200);
    assertThat(rest.events())
        .extracting(
            vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository.Entry
                ::position)
        .containsExactly(2L, 3L);
    assertThat(rest.highestPosition()).isEqualTo(3);
    var empty = read.readAfter(notice, 3, 200);
    assertThat(empty.events()).isEmpty();
    assertThat(empty.highestPosition()).isEqualTo(3);
    assertThat(read.readAfter(readiness, 0, 100).events()).hasSize(1);
    assertThatIllegalArgumentException().isThrownBy(() -> read.readAfter(notice, 4, 1));
    var readOnly = new TransactionTemplate(f.tx.getTransactionManager());
    readOnly.setReadOnly(true);
    var withinCaller = readOnly.execute(s -> read.readAfter(notice, 0, 200));
    assertThat(withinCaller.events()).hasSize(3);
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isOne();
    f.jdbc.update("UPDATE finance_publication_fence SET last_notice_position=4 WHERE id=1");
    assertThatIllegalStateException().isThrownBy(() -> read.readAfter(notice, 3, 200));
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  @Tag("AC-S2-F15-009-03")
  void concurrentPublishersWaitForCommitAndAllocateGaplessStreamPositions() throws Exception {
    var f = fixture();
    var write = publisher(f);
    var when = java.time.Instant.parse("2026-12-01T00:00:00Z");
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var first =
            pool.submit(() ->
                f.tx.execute(s -> {
                  f.jdbc.queryForList(
                      "SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
                  var publication =
                      write.publish(List.of(), List.of(signal(f, Stream.READINESS)), when);
                  holdFence(held, release);
                  return publication;
                }));
        assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
        var read =
            new vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter
                .OutcomeFeedReadRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
        var beforeCommit =
            read.readAfter(
                vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository
                    .Stream.READINESS,
                0,
                100);
        assertThat(beforeCommit.events()).isEmpty();
        assertThat(beforeCommit.highestPosition()).isZero();
        var second =
            pool.submit(() ->
                f.tx.execute(s -> {
                  f.jdbc.queryForList(
                      "SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
                  return write.publish(
                      List.of(), List.of(signal(f, Stream.READINESS)), when.minusSeconds(1));
                }));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(second).isNotDone();
        release.countDown();
        assertThat(first.get(10, TimeUnit.SECONDS).readinessPosition()).isOne();
        var last = second.get(10, TimeUnit.SECONDS);
        assertThat(last.revision()).isEqualTo(2);
        assertThat(last.readinessPosition()).isEqualTo(2);
        assertThat(last.postedAt()).isEqualTo(when);
        var firstPage =
            read.readAfter(
                vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository
                    .Stream.READINESS,
                0,
                1);
        assertThat(firstPage.highestPosition()).isOne();
        assertThat(firstPage.events()).hasSize(1);
        var secondPage =
            read.readAfter(
                vn.edu.hust.dmhust.modules.finance.application.port.read.OutcomeFeedReadRepository
                    .Stream.READINESS,
                1,
                1);
        assertThat(secondPage.highestPosition()).isEqualTo(2);
        assertThat(
                f.jdbc.queryForList(
                    "SELECT position FROM finance_outcome ORDER BY position", Long.class))
            .containsExactly(1L, 2L);
      } finally {
        release.countDown();
      }
    }
  }

  private static void holdFence(CountDownLatch held, CountDownLatch release) {
    held.countDown();
    try {
      if (!release.await(15, TimeUnit.SECONDS))
        throw new IllegalStateException("Release timed out");
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(error);
    }
  }

  private PublicationWriteRepositoryAdapter publisher(Fixture f) {
    return new PublicationWriteRepositoryAdapter(new NamedParameterJdbcTemplate(f.jdbc));
  }

  private Outcome signal(Fixture f, Stream stream) {
    return new Outcome(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "1",
        f.actor,
        null,
        "FINANCE",
        stream == Stream.NOTICE ? "INVOICE_ISSUED" : "FINANCIAL_READINESS_CHANGED",
        stream,
        null,
        "invoice",
        f.invoice.toString());
  }

  private void lockParents(Fixture f) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
    f.jdbc.queryForList(
        "SELECT id FROM finance_invoice WHERE id IN (?,?) ORDER BY id FOR UPDATE",
        f.invoice,
        f.otherInvoice);
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  @Tag("AC-S2-F15-009-03")
  void publicationRollsBackLedgerCountersAndOutcomesTogether() throws Exception {
    var f = fixture();
    var write = publisher(f);
    var when = java.time.Instant.parse("2026-12-01T00:00:00Z");
    var posting =
        new Posting(
            UUID.randomUUID(),
            f.invoice,
            Kind.ORIGINAL,
            java.math.BigInteger.valueOf(100),
            f.invoice,
            f.actor);
    var notice = signal(f, Stream.NOTICE);
    var ready = signal(f, Stream.READINESS);
    var internal = signal(f, Stream.INTERNAL);
    assertThatIllegalStateException()
        .isThrownBy(() -> write.publish(List.of(posting), List.of(notice), when));
    f.tx.executeWithoutResult(s -> {
      lockParents(f);
      write.publish(List.of(posting), List.of(notice, ready, internal), when);
      s.setRollbackOnly();
    });
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_outcome", Integer.class))
        .isZero();
    var committed =
        f.tx.execute(s -> {
          lockParents(f);
          return write.publish(List.of(posting), List.of(notice, ready, internal), when);
        });
    assertThat(committed.revision()).isOne();
    assertThat(committed.noticePosition()).isOne();
    assertThat(committed.readinessPosition()).isOne();
    assertThatThrownBy(() ->
            f.tx.execute(s -> {
              lockParents(f);
              return write.publish(List.of(posting), List.of(notice), when);
            }))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23505");
    assertThat(
            f.jdbc.queryForObject(
                "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isOne();
    var next =
        f.tx.execute(s -> {
          lockParents(f);
          return write.publish(
              List.of(), List.of(signal(f, Stream.READINESS)), when.minusSeconds(1));
        });
    assertThat(next.revision()).isEqualTo(2);
    assertThat(next.postedAt()).isEqualTo(when);
    assertThat(next.noticePosition()).isOne();
    assertThat(next.readinessPosition()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  @Tag("AC-S2-F15-009-03")
  void publicationPreservesOrderAndRollsBackAcrossBatchBoundaries() throws Exception {
    var f = fixture();
    var write = publisher(f);
    var when = java.time.Instant.parse("2026-12-01T00:00:00Z");
    var postings = new ArrayList<Posting>();
    var outcomes = new ArrayList<Outcome>();
    var streams = List.of(Stream.INTERNAL, Stream.NOTICE, Stream.READINESS);
    for (int i = 0; i < 101; i++) {
      postings.add(
          new Posting(
              UUID.randomUUID(),
              null,
              Kind.NO_CHARGE_RESULT,
              java.math.BigInteger.ZERO,
              UUID.randomUUID(),
              f.actor));
      outcomes.add(signal(f, streams.get(i % streams.size())));
    }
    var last = outcomes.set(100, outcomes.getFirst());
    var competing = List.of(signal(f, Stream.NOTICE), signal(f, Stream.READINESS));
    var held = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(2)) {
      try {
        var failing =
            pool.submit(() ->
                f.tx.executeWithoutResult(s -> {
                  lockParents(f);
                  // Keep the fence locked until the competing publisher queues.
                  write.publish(List.of(), List.of(signal(f, Stream.NOTICE)), when.plusSeconds(1));
                  holdFence(held, release);
                  write.publish(postings, outcomes, when.plusSeconds(1));
                }));
        assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
        var waiting =
            pool.submit(() ->
                f.tx.execute(s -> {
                  f.jdbc.queryForList(
                      "SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.actor);
                  return write.publish(List.of(), competing, when);
                }));
        LockWaits.awaitWaiters(f.jdbc, 1);
        assertThat(waiting).isNotDone();
        release.countDown();
        refuses("23505", () -> failing.get(10, TimeUnit.SECONDS));
        assertThat(waiting.get(10, TimeUnit.SECONDS)).isEqualTo(new Published(1, when, 1, 1));
      } finally {
        release.countDown();
      }
    }
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_ledger_event", Integer.class))
        .isZero();
    assertThat(f.jdbc.queryForList("SELECT event_id FROM finance_outcome", UUID.class))
        .containsExactlyInAnyOrderElementsOf(competing.stream().map(Outcome::eventId).toList());

    outcomes.set(100, last);
    var result =
        f.tx.execute(s -> {
          lockParents(f);
          return write.publish(postings, outcomes, when);
        });
    assertThat(result).isEqualTo(new Published(2, when, 35, 34));
    assertThat(
            f.jdbc.queryForList(
                "SELECT id FROM finance_ledger_event WHERE invoice_id IS NULL ORDER BY event_ordinal",
                UUID.class))
        .containsExactlyElementsOf(postings.stream().map(Posting::id).toList());
    for (var stream : List.of(Stream.NOTICE, Stream.READINESS)) {
      long end = stream == Stream.NOTICE ? 35 : 34;
      assertThat(
              f.jdbc.queryForList(
                  "SELECT position FROM finance_outcome WHERE stream=? ORDER BY position",
                  Long.class,
                  stream.name()))
          .containsExactlyElementsOf(
              java.util.stream.LongStream.rangeClosed(1, end).boxed().toList());
      assertThat(
              f.jdbc.queryForList(
                  "SELECT event_id FROM finance_outcome WHERE ledger_revision=2 AND stream=? ORDER BY position",
                  UUID.class,
                  stream.name()))
          .containsExactlyElementsOf(
              outcomes.stream().filter(o -> o.stream() == stream).map(Outcome::eventId).toList());
    }
    assertThat(
            f.jdbc.queryForObject(
                "SELECT count(*) FROM finance_outcome WHERE stream='INTERNAL' AND position IS NULL AND recipient IS NULL AND corrects_event_id IS NULL",
                Integer.class))
        .isEqualTo(34);
  }

  private record Fixture(
      JdbcTemplate jdbc,
      UUID actor,
      UUID invoice,
      UUID otherInvoice,
      UUID correction,
      UUID room,
      UUID roomType,
      TransactionTemplate tx) {}

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    UUID actor = UUID.randomUUID(), evidence = UUID.randomUUID(), correction = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at) VALUES (?,?,'STUDENT','synthetic',now(),now())",
        actor,
        actor + "@example.invalid");
    jdbc.update(
        "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at) VALUES (?,'SYNTHETIC','Synthetic','PENDING',now(),now(),now())",
        actor);
    jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'CORRECTION',decode('01','hex'),?,1,'text/plain',?,now(),false)",
        evidence,
        "0".repeat(64),
        actor);
    jdbc.update(
        "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Synthetic correction',?,now())",
        correction,
        UUID.randomUUID(),
        evidence,
        actor);
    List<UUID> invoices = new ArrayList<>();
    tx.executeWithoutResult(s -> {
      for (int month = 10; month <= 11; month++) {
        UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
        jdbc.update(
            "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
            result,
            actor,
            LocalDate.of(2026, month, 1),
            revision);
        jdbc.update(
            "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',now(),?)",
            revision,
            result,
            actor);
        jdbc.update(
            "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,'2026-12-01T00:00Z','2026-12-01',100,?,1)",
            invoice,
            result,
            invoice.toString(),
            revision);
        invoices.add(invoice);
      }
    });
    var h = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var type = h.roomType("Synthetic-" + actor, 1, 100, "ACTIVE", date);
    UUID room = h.room(h.building(1), "101", type, date);
    return new Fixture(
        jdbc, actor, invoices.getFirst(), invoices.getLast(), correction, room, type.id(), tx);
  }

  private void refuses(String state, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
    assertThatThrownBy(action)
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo(state);
  }

  @Test
  @Tag("AC-S2-F15-005-02")
  void immutableChargeLinesRequireActualMonthLengthAndKindSpecificSources() throws Exception {
    var f = fixture();
    String insert =
        "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,'2024-02-01','RENT',1,?,1,'{}',100,'v1','stay-rev','rent-rev','{}')";
    refuses(
        "23514", () -> f.jdbc.update(insert, UUID.randomUUID(), f.invoice, f.room, f.roomType, 28));
    f.jdbc.update(insert, UUID.randomUUID(), f.invoice, f.room, f.roomType, 29);
    refuses("23514", () -> f.jdbc.update("UPDATE finance_invoice_line SET rounded_amount=1"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_invoice_line"));
    String incompleteUtility = insert.replace("'RENT'", "'WATER'");
    refuses(
        "23514",
        () ->
            f.jdbc.update(incompleteUtility, UUID.randomUUID(), f.invoice, f.room, f.roomType, 29));
  }

  private void adjustment(Fixture f, UUID invoice) {
    f.jdbc.update(
        "INSERT INTO finance_adjustment(id,invoice_id,amount,reason,actor,posted_at,service_period,source_correction_identity,ledger_revision) VALUES (?,?,-10,'Synthetic correction',?,now(),'2026-11-01',?,2)",
        UUID.randomUUID(),
        invoice,
        f.actor,
        f.correction);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-RT-03")
  void correctionOriginMayAffectTwoInvoicesButOnlyOnceOnEach() throws Exception {
    var f = fixture();
    adjustment(f, f.invoice);
    adjustment(f, f.otherInvoice);
    refuses("23505", () -> adjustment(f, f.invoice));
    refuses("23514", () -> f.jdbc.update("UPDATE finance_adjustment SET amount=-1"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_adjustment"));
    assertThat(f.jdbc.queryForObject("SELECT count(*) FROM finance_adjustment", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  @Tag("AC-S2-F15-008-01")
  void ledgerRetainsPostingCutAndImmutableSourceDeduplication() throws Exception {
    var f = fixture();
    UUID source = UUID.randomUUID();
    String insert =
        "INSERT INTO finance_ledger_event(id,invoice_id,kind,signed_amount,posted_at,ledger_revision,event_ordinal,source_id,actor_id) VALUES (?,?,'ORIGINAL',100,'2026-12-01T00:00Z',1,0,?,?)";
    f.jdbc.update(insert, UUID.randomUUID(), f.invoice, source, f.actor);
    refuses(
        "23505",
        () -> f.jdbc.update(insert, UUID.randomUUID(), f.invoice, UUID.randomUUID(), f.actor));
    refuses(
        "23514",
        () ->
            f.jdbc.update(
                insert.replace("'ORIGINAL',100", "'ORIGINAL',-100"),
                UUID.randomUUID(),
                f.invoice,
                UUID.randomUUID(),
                f.actor));
    refuses(
        "23505",
        () ->
            f.jdbc.update(
                insert.replace(",1,0,", ",2,0,"), UUID.randomUUID(), f.invoice, source, f.actor));
    refuses("23514", () -> f.jdbc.update("UPDATE finance_ledger_event SET signed_amount=1"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_ledger_event"));
    assertThat(
            f.jdbc.queryForObject(
                "SELECT sum(signed_amount) FROM finance_ledger_event WHERE posted_at <= '2026-11-30T23:59:59Z'",
                java.math.BigDecimal.class))
        .isNull();
    assertThat(
            f.jdbc.queryForObject(
                "SELECT sum(signed_amount) FROM finance_ledger_event WHERE posted_at <= '2026-12-01T00:00Z' AND ledger_revision<=1",
                java.math.BigDecimal.class))
        .isEqualByComparingTo("100");
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  void outcomeStreamsHaveSeparatePositionsAndNullRecipientIsDeduplicated() throws Exception {
    var f = fixture();
    UUID source = UUID.randomUUID();
    String insert =
        "INSERT INTO finance_outcome(event_id,source_id,source_revision,owner,audience,type,posted_at,ledger_revision,stream,position,record_type,record_ref) VALUES (?,?,'1',?,'FINANCE',?,now(),1,?,?,'invoice','synthetic')";
    f.jdbc.update(insert, UUID.randomUUID(), source, f.actor, "INVOICE_ISSUED", "NOTICE", 1L);
    f.jdbc.update(
        insert, UUID.randomUUID(), source, f.actor, "FINANCIAL_READINESS_CHANGED", "READINESS", 1L);
    refuses(
        "23505",
        () ->
            f.jdbc.update(
                insert, UUID.randomUUID(), source, f.actor, "INVOICE_ISSUED", "NOTICE", 2L));
    refuses(
        "23514",
        () ->
            f.jdbc.update(
                insert,
                UUID.randomUUID(),
                UUID.randomUUID(),
                f.actor,
                "NO_CHARGE_RESULT",
                "INTERNAL",
                1L));
    f.jdbc.update(
        insert,
        UUID.randomUUID(),
        UUID.randomUUID(),
        f.actor,
        "NO_CHARGE_RESULT",
        "INTERNAL",
        null);
    refuses("23514", () -> f.jdbc.update("UPDATE finance_outcome SET position=2"));
    refuses("23514", () -> f.jdbc.update("DELETE FROM finance_outcome"));
  }
}
