package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository.ZeroResult;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository.Preview;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

class BillingBatchWriteParityIT {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private static final LocalDate MONTH = LocalDate.of(2026, 11, 1);
  private static final LocalDate DUE = LocalDate.of(2026, 12, 15);
  private static final int BATCH = 250;

  private record CountingDs(
      DataSource dataSource,
      AtomicInteger statements,
      List<String> sqlLog,
      boolean trackFence,
      AtomicInteger statementsUnderFence) {}

  private record Fixture(
      JdbcTemplate rawJdbc,
      CountingDs counting,
      NamedParameterJdbcTemplate named,
      TransactionTemplate tx,
      UUID actor,
      UUID room,
      UUID roomType,
      List<UUID> students,
      PublicationWriteRepositoryAdapter publication,
      MonthResultWriteRepositoryAdapter monthResults,
      BillingIssueWriteRepositoryAdapter issues) {}

  private Fixture setup(int studentCount) throws Exception {
    var rawDs =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var rawJdbc = new JdbcTemplate(rawDs);
    var actor = UUID.randomUUID();
    rawJdbc.update(
        "INSERT INTO user_account(id,login_email,classification,full_name,password_hash,created_at,updated_at) VALUES (?,?,'STAFF','Batch Finance','no-login',now(),now())",
        actor,
        actor + "@example.invalid");
    var housing = new HousingFixtures(rawJdbc);
    var type = housing.roomType(4, LocalDate.of(2026, 1, 1));
    var room = housing.room(housing.building(1), "101", type, LocalDate.of(2026, 1, 1));

    var students = new ArrayList<UUID>(studentCount);
    for (int i = 0; i < studentCount; i++) {
      var id = UUID.randomUUID();
      students.add(id);
    }
    rawJdbc.execute(
        (org.springframework.jdbc.core.ConnectionCallback<Void>)
            conn -> {
              var ids = students.toArray(UUID[]::new);
              var emails =
                  students.stream().map(s -> s + "@example.invalid").toArray(String[]::new);
              var codes =
                  students.stream()
                      .map(s -> s.toString().replace("-", "").substring(0, 20))
                      .toArray(String[]::new);
              try (var ps =
                  conn.prepareStatement(
                      "INSERT INTO user_account(id,login_email,classification,password_hash,created_at,updated_at)"
                          + " SELECT u.id,u.email,'STUDENT','synthetic',now(),now()"
                          + " FROM UNNEST(?::uuid[],?::text[]) AS u(id,email)")) {
                ps.setArray(1, conn.createArrayOf("uuid", ids));
                ps.setArray(2, conn.createArrayOf("text", emails));
                ps.executeUpdate();
              }
              try (var ps =
                  conn.prepareStatement(
                      "INSERT INTO student(account_id,student_id,full_name,profile_status,submitted_at,created_at,updated_at)"
                          + " SELECT u.id,u.code,'Synthetic','PENDING',now(),now(),now()"
                          + " FROM UNNEST(?::uuid[],?::text[]) AS u(id,code)")) {
                ps.setArray(1, conn.createArrayOf("uuid", ids));
                ps.setArray(2, conn.createArrayOf("text", codes));
                ps.executeUpdate();
              }
              return null;
            });

    var statements = new AtomicInteger();
    var underFence = new AtomicInteger();
    var fenceHeld = new boolean[] {false};
    var sqlLog = Collections.synchronizedList(new ArrayList<String>());
    var proxyDs =
        new DelegatingDataSource(rawDs) {
          @Override
          public Connection getConnection() throws java.sql.SQLException {
            return wrapConnection(super.getConnection(), statements, underFence, fenceHeld, sqlLog);
          }

          @Override
          public Connection getConnection(String username, String password)
              throws java.sql.SQLException {
            return wrapConnection(
                super.getConnection(username, password), statements, underFence, fenceHeld, sqlLog);
          }
        };
    var named = new NamedParameterJdbcTemplate(proxyDs);
    var manager = new DataSourceTransactionManager(proxyDs);
    var tx = new TransactionTemplate(manager);
    var pub = new PublicationWriteRepositoryAdapter(named);
    var results = new MonthResultWriteRepositoryAdapter(named, pub);
    var issues = new BillingIssueWriteRepositoryAdapter(named, pub);
    return new Fixture(
        rawJdbc,
        new CountingDs(proxyDs, statements, sqlLog, true, underFence),
        named,
        tx,
        actor,
        room,
        type.id(),
        students,
        pub,
        results,
        issues);
  }

  private static Connection wrapConnection(
      Connection delegate,
      AtomicInteger statements,
      AtomicInteger underFence,
      boolean[] fenceHeld,
      List<String> sqlLog) {
    return (Connection)
        Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[] {Connection.class},
            (proxy, method, args) -> {
              if ("prepareStatement".equals(method.getName()) && args != null && args.length >= 1) {
                String sql = (String) args[0];
                PreparedStatement ps = (PreparedStatement) method.invoke(delegate, args);
                return wrapStatement(ps, sql, statements, underFence, fenceHeld, sqlLog);
              }
              if ("commit".equals(method.getName()) || "rollback".equals(method.getName())) {
                fenceHeld[0] = false;
              }
              return method.invoke(delegate, args);
            });
  }

  private static PreparedStatement wrapStatement(
      PreparedStatement delegate,
      String sql,
      AtomicInteger statements,
      AtomicInteger underFence,
      boolean[] fenceHeld,
      List<String> sqlLog) {
    return (PreparedStatement)
        Proxy.newProxyInstance(
            PreparedStatement.class.getClassLoader(),
            new Class<?>[] {PreparedStatement.class},
            (proxy, method, args) -> {
              String name = method.getName();
              if ("execute".equals(name)
                  || "executeQuery".equals(name)
                  || "executeUpdate".equals(name)
                  || "executeBatch".equals(name)
                  || "executeLargeUpdate".equals(name)) {
                statements.incrementAndGet();
                sqlLog.add(sql);
                if (sql.contains("finance_publication_fence") && sql.contains("FOR UPDATE")) {
                  fenceHeld[0] = true;
                }
                if (fenceHeld[0]) {
                  underFence.incrementAndGet();
                }
                if (sql.contains("UPDATE finance_publication_fence")) {
                  fenceHeld[0] = false;
                }
              }
              return method.invoke(delegate, args);
            });
  }

  private List<BillingIssueRecord.Line> threeLines(UUID room, UUID type) {
    return List.of(
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type,
            MONTH,
            BillingIssueRecord.Kind.RENT,
            30,
            30,
            BigDecimal.ONE,
            "{\"rate\":1000}",
            BigInteger.valueOf(1000),
            "v1",
            "stay-1",
            "{\"stay\":\"1\"}",
            "rent-1",
            null,
            null),
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type,
            MONTH,
            BillingIssueRecord.Kind.ELECTRICITY,
            30,
            30,
            new BigDecimal("10.500000"),
            "{\"kwh\":10.5}",
            BigInteger.valueOf(210),
            "v1",
            "stay-1",
            "{\"meter\":\"e1\"}",
            null,
            "read-e1",
            "tariff-e1"),
        new BillingIssueRecord.Line(
            UUID.randomUUID(),
            room,
            type,
            MONTH,
            BillingIssueRecord.Kind.WATER,
            30,
            30,
            new BigDecimal("2.000000"),
            "{\"m3\":2}",
            BigInteger.valueOf(40),
            "v1",
            "stay-1",
            "{\"meter\":\"w1\"}",
            null,
            "read-w1",
            "tariff-w1"));
  }

  @Test
  void savePreviewsAndIssueUseConstantStatementCountWithExactRowParity() throws Exception {
    var f = setup(BATCH);
    var previews =
        f.students().stream()
            .map(s -> new Preview(s, MONTH, "{\"v\":1}", "{\"complete\":true}", null))
            .toList();

    f.counting().statements().set(0);
    f.counting().statementsUnderFence().set(0);
    f.counting().sqlLog().clear();
    var saved =
        f.tx()
            .execute(s -> {
              new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
              f.counting().statements().set(0);
              f.counting().statementsUnderFence().set(0);
              return f.monthResults().savePreviews(previews, f.actor(), AT);
            });
    assertThat(saved)
        .hasSize(BATCH)
        .allSatisfy(p -> {
          assertThat(p.revision()).isEqualTo(1L);
          assertThat(p.state()).isEqualTo("PREVIEW");
          assertThat(p.preservedCompleted()).isFalse();
        });
    // 1 lock SELECT + 1 INSERT result + 1 INSERT revision + 4 publish = 7 statements total,
    // and only 4 under the global publication fence.
    assertThat(f.counting().statements().get()).isEqualTo(7);
    assertThat(f.counting().statementsUnderFence().get()).isEqualTo(4);

    // Issue 245 positive (3 lines each = 735 lines) + 5 zero-charge results = 250 total.
    var byStudent =
        new HashMap<
            UUID,
            vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository
                .SavedPreview>();
    for (var sp : saved) byStudent.put(sp.studentAccountId(), sp);
    var positives = new ArrayList<BillingIssueRecord>();
    var zeros = new ArrayList<ZeroResult>();
    for (int i = 0; i < BATCH; i++) {
      var student = f.students().get(i);
      var sp = byStudent.get(student);
      if (i < 245) {
        var lines = threeLines(f.room(), f.roomType());
        positives.add(
            new BillingIssueRecord(
                UUID.randomUUID(),
                sp.resultId(),
                sp.currentRevisionId(),
                student,
                MONTH,
                DUE,
                BigInteger.valueOf(1250),
                lines));
      } else {
        zeros.add(new ZeroResult(sp.resultId(), sp.currentRevisionId(), student, MONTH));
      }
    }

    var published =
        f.tx()
            .execute(s -> {
              new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
              f.counting().statements().set(0);
              f.counting().statementsUnderFence().set(0);
              return f.issues().issue(positives, zeros, f.actor(), AT.plusSeconds(10));
            });

    // 1 forecast + 2 advance + 1 invoice + 1 line + 4 publish = 9 statements total,
    // and only 4 under the global publication fence.
    assertThat(f.counting().statements().get()).isEqualTo(9);
    assertThat(f.counting().statementsUnderFence().get()).isEqualTo(4);
    assertThat(published.revision()).isEqualTo(2L);
    assertThat(published.noticePosition()).isEqualTo(245L);
    assertThat(published.readinessPosition()).isEqualTo(500L); // 250 preview + 250 issue

    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_month_result WHERE state='ISSUED'",
                    Integer.class))
        .isEqualTo(245);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_month_result WHERE state='NO_CHARGE'",
                    Integer.class))
        .isEqualTo(5);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_month_result_revision", Integer.class))
        .isEqualTo(500);
    assertThat(f.rawJdbc().queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isEqualTo(245);
    assertThat(
            f.rawJdbc().queryForObject("SELECT count(*) FROM finance_invoice_line", Integer.class))
        .isEqualTo(735);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_ledger_event WHERE ledger_revision=2 AND kind='ORIGINAL'",
                    Integer.class))
        .isEqualTo(245);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_ledger_event WHERE ledger_revision=2 AND kind='NO_CHARGE_RESULT'",
                    Integer.class))
        .isEqualTo(5);
    // Exact ordinals 0..249
    assertThat(
            f.rawJdbc()
                .queryForList(
                    "SELECT event_ordinal FROM finance_ledger_event WHERE ledger_revision=2 ORDER BY event_ordinal",
                    Integer.class))
        .containsExactlyElementsOf(java.util.stream.IntStream.range(0, 250).boxed().toList());
    // Gapless NOTICE positions 1..245
    assertThat(
            f.rawJdbc()
                .queryForList(
                    "SELECT position FROM finance_outcome WHERE stream='NOTICE' ORDER BY position",
                    Long.class))
        .containsExactlyElementsOf(
            java.util.stream.LongStream.rangeClosed(1, 245).boxed().toList());
  }

  @Test
  void midBatchMixedSavePreviewsPreservesCompletedAndVerifiesCorrections() throws Exception {
    var f = setup(4);
    var evidence = UUID.randomUUID();
    var validCorrection = UUID.randomUUID();
    f.rawJdbc()
        .update(
            "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'CORRECTION',decode('01','hex'),?,1,'text/plain',?,?,false)",
            evidence,
            "0".repeat(64),
            f.actor(),
            Timestamp.from(AT.minusSeconds(10)));
    f.rawJdbc()
        .update(
            "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,corrected_revision,evidence_reference,reason,actor_id,recorded_at) VALUES (?,'READING',?,'1','2',?,'Valid',?,?)",
            validCorrection,
            UUID.randomUUID(),
            evidence,
            f.actor(),
            Timestamp.from(AT.minusSeconds(5)));

    // Seed student 0 (ISSUED), student 1 (PREVIEW rev 1). Students 2 and 3 are new.
    var firstBatch =
        f.tx()
            .execute(s -> {
              new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
              return f.monthResults()
                  .savePreviews(
                      List.of(
                          new Preview(
                              f.students().get(0), MONTH, "{\"v\":1}", "{\"complete\":true}", null),
                          new Preview(
                              f.students().get(1),
                              MONTH,
                              "{\"v\":1}",
                              "{\"complete\":false}",
                              null)),
                      f.actor(),
                      AT);
            });
    var s0 =
        firstBatch.stream()
            .filter(p -> p.studentAccountId().equals(f.students().get(0)))
            .findFirst()
            .orElseThrow();
    f.tx()
        .executeWithoutResult(s -> {
          new FinanceBillingGuardAdapter(f.named()).lock(Set.of(f.students().get(0)));
          f.issues()
              .issue(
                  List.of(),
                  List.of(
                      new ZeroResult(
                          s0.resultId(), s0.currentRevisionId(), s0.studentAccountId(), MONTH)),
                  f.actor(),
                  AT.plusSeconds(1));
        });

    // Save batch with preserved (0), updated preview (1) with valid correction, new (2), new (3)
    var mixed =
        f.tx()
            .execute(s -> {
              new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
              return f.monthResults()
                  .savePreviews(
                      List.of(
                          new Preview(
                              f.students().get(0), MONTH, "{\"v\":9}", "{\"complete\":true}", null),
                          new Preview(
                              f.students().get(1),
                              MONTH,
                              "{\"v\":2}",
                              "{\"complete\":true}",
                              validCorrection),
                          new Preview(
                              f.students().get(2),
                              MONTH,
                              "{\"v\":1}",
                              "{\"complete\":false}",
                              null),
                          new Preview(
                              f.students().get(3),
                              MONTH,
                              "{\"v\":1}",
                              "{\"complete\":true}",
                              validCorrection)),
                      f.actor(),
                      AT.plusSeconds(2));
            });
    assertThat(mixed).hasSize(4);
    var map =
        new HashMap<
            UUID,
            vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository
                .SavedPreview>();
    mixed.forEach(p -> map.put(p.studentAccountId(), p));
    assertThat(map.get(f.students().get(0)).preservedCompleted()).isTrue();
    assertThat(map.get(f.students().get(0)).state()).isEqualTo("NO_CHARGE");
    assertThat(map.get(f.students().get(1)).revision()).isEqualTo(2L);
    assertThat(map.get(f.students().get(1)).preservedCompleted()).isFalse();
    assertThat(map.get(f.students().get(2)).revision()).isEqualTo(1L);
    assertThat(map.get(f.students().get(3)).revision()).isEqualTo(1L);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_month_result_revision WHERE source_correction_id=?",
                    Integer.class,
                    validCorrection))
        .isEqualTo(2);

    // Unknown correction ID anywhere in the batch fails and rolls back everything
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx()
                .execute(s -> {
                  new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
                  return f.monthResults()
                      .savePreviews(
                          List.of(
                              new Preview(
                                  f.students().get(1),
                                  MONTH,
                                  "{\"v\":3}",
                                  "{\"complete\":true}",
                                  null),
                              new Preview(
                                  f.students().get(2),
                                  MONTH,
                                  "{\"v\":2}",
                                  "{\"complete\":true}",
                                  UUID.randomUUID())),
                          f.actor(),
                          AT.plusSeconds(3));
                }))
        .withMessageContaining("Unverified or future source correction");
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT revision FROM finance_month_result WHERE student_account_id=?",
                    Long.class,
                    f.students().get(1)))
        .isEqualTo(2L);
  }

  @Test
  void issueAndSavePreviewsRollBackCompletelyOnMidBatchConflict() throws Exception {
    var f = setup(10);
    // Constraint failure on last row of savePreviews rolls back all 10
    var badPreviews = new ArrayList<Preview>();
    for (int i = 0; i < 10; i++) {
      String basis = i == 9 ? "[]" : "{\"v\":1}";
      badPreviews.add(new Preview(f.students().get(i), MONTH, basis, "{\"complete\":true}", null));
    }
    assertThatThrownBy(() ->
            f.tx()
                .execute(s -> {
                  new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
                  return f.monthResults().savePreviews(badPreviews, f.actor(), AT);
                }))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23514");
    assertThat(
            f.rawJdbc().queryForObject("SELECT count(*) FROM finance_month_result", Integer.class))
        .isZero();
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isZero();

    // Now persist 10 valid previews
    var saved =
        f.tx()
            .execute(s -> {
              new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
              return f.monthResults()
                  .savePreviews(
                      f.students().stream()
                          .map(st ->
                              new Preview(st, MONTH, "{\"v\":1}", "{\"complete\":true}", null))
                          .toList(),
                      f.actor(),
                      AT);
            });
    assertThat(saved).hasSize(10);

    // Stale basis revision on last row of issue() rolls back all 10
    var stalePositives = new ArrayList<BillingIssueRecord>();
    for (int i = 0; i < 10; i++) {
      var sp = saved.get(i);
      stalePositives.add(
          new BillingIssueRecord(
              UUID.randomUUID(),
              sp.resultId(),
              i == 9 ? UUID.randomUUID() : sp.currentRevisionId(),
              sp.studentAccountId(),
              MONTH,
              DUE,
              BigInteger.valueOf(1250),
              threeLines(f.room(), f.roomType())));
    }
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            f.tx()
                .execute(s -> {
                  new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
                  return f.issues().issue(stalePositives, List.of(), f.actor(), AT.plusSeconds(1));
                }))
        .withMessageContaining("Missing, stale or already issued preview");
    assertThat(f.rawJdbc().queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(
            f.rawJdbc().queryForObject("SELECT count(*) FROM finance_invoice_line", Integer.class))
        .isZero();
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_month_result WHERE state='PREVIEW'",
                    Integer.class))
        .isEqualTo(10);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(1L);

    // Duplicate line PK mid-batch rolls back all 10 invoices and results
    var sharedLineId = UUID.randomUUID();
    var dupLinePositives = new ArrayList<BillingIssueRecord>();
    for (int i = 0; i < 10; i++) {
      var sp = saved.get(i);
      var lines = new ArrayList<>(threeLines(f.room(), f.roomType()));
      if (i == 2 || i == 8) {
        var first = lines.getFirst();
        lines.set(
            0,
            new BillingIssueRecord.Line(
                sharedLineId,
                first.roomId(),
                first.roomTypeId(),
                first.serviceMonth(),
                first.kind(),
                first.nights(),
                first.monthDays(),
                first.quantity(),
                first.exactBasisJson(),
                first.roundedAmount(),
                first.roundingRuleVersion(),
                first.assignmentRevision(),
                first.basisRefsJson(),
                first.rentRevision(),
                first.readingRevision(),
                first.tariffRevision()));
      }
      dupLinePositives.add(
          new BillingIssueRecord(
              UUID.randomUUID(),
              sp.resultId(),
              sp.currentRevisionId(),
              sp.studentAccountId(),
              MONTH,
              DUE,
              BigInteger.valueOf(1250),
              lines));
    }
    assertThatThrownBy(() ->
            f.tx()
                .execute(s -> {
                  new FinanceBillingGuardAdapter(f.named()).lock(Set.copyOf(f.students()));
                  return f.issues()
                      .issue(dupLinePositives, List.of(), f.actor(), AT.plusSeconds(1));
                }))
        .rootCause()
        .isInstanceOf(java.sql.SQLException.class)
        .extracting("SQLState")
        .isEqualTo("23505");
    assertThat(f.rawJdbc().queryForObject("SELECT count(*) FROM finance_invoice", Integer.class))
        .isZero();
    assertThat(
            f.rawJdbc().queryForObject("SELECT count(*) FROM finance_invoice_line", Integer.class))
        .isZero();
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT count(*) FROM finance_month_result WHERE state='PREVIEW'",
                    Integer.class))
        .isEqualTo(10);
    assertThat(
            f.rawJdbc()
                .queryForObject(
                    "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class))
        .isEqualTo(1L);
  }
}
