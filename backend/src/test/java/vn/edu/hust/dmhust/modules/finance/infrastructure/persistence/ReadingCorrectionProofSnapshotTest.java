package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingSnapshotReadRepository.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.ReadingSnapshotReadRepositoryAdapter;

/** Mocked JDBC source seam; the paired PostgreSQL test separately verifies actual SQL joins. */
class ReadingCorrectionProofSnapshotTest {
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");
  private final UUID meter = UUID.randomUUID(),
      room = UUID.randomUUID(),
      target = UUID.randomUUID(),
      actor = UUID.randomUUID();
  private final NamedParameterJdbcOperations jdbc = mock(NamedParameterJdbcOperations.class);
  private final JdbcOperations raw = mock(JdbcOperations.class);
  private final List<Map<String, Object>> retained = new ArrayList<>();
  private final FinanceEvidence source =
      file(FinanceEvidence.Kind.CORRECTION, "synthetic correction input");
  private final FinanceEvidence ordinary =
      file(FinanceEvidence.Kind.READING_SOURCE, "synthetic original source");
  private FinanceEvidence cycle;
  private ReadingSnapshotReadRepositoryAdapter repository;

  @AfterEach
  void cleanup() {
    TransactionSynchronizationManager.clear();
  }

  private FinanceEvidence file(FinanceEvidence.Kind kind, String body) {
    return FinanceEvidence.create(
        UUID.randomUUID(),
        kind,
        "text/plain",
        body.getBytes(StandardCharsets.UTF_8),
        actor,
        AT.plusSeconds(600));
  }

  private FinanceEvidence cycle(int from, String opening, int to, String closing) {
    return file(
        FinanceEvidence.Kind.ROLLOVER,
        "{\"version\":\"v1\",\"meterId\":\""
            + meter
            + "\",\"registerLimit\":\"100\",\"cycleCount\":1,\"observations\":[{\"observedAt\":\""
            + AT.plusSeconds(from)
            + "\",\"registerValue\":\""
            + opening
            + "\"},{\"observedAt\":\""
            + AT.plusSeconds(to)
            + "\",\"registerValue\":\""
            + closing
            + "\"}],\"reason\":\"documented full cycle\"}");
  }

  private Map<String, Object> evidence(FinanceEvidence f) {
    var row = new HashMap<String, Object>();
    row.put("id", f.id());
    row.put("evidence_id", f.id());
    row.put("evidence_reference", f.id());
    row.put("kind", f.kind().name());
    row.put("content", f.content());
    row.put("sha256", f.sha256());
    row.put("size_bytes", f.sizeBytes());
    row.put("media_type", f.mediaType());
    row.put("actor_id", actor);
    row.put("created_at", Timestamp.from(f.createdAt()));
    return row;
  }

  private Map<String, Object> reading(int seconds, String value) {
    var row = new HashMap<String, Object>();
    row.put("meter_id", meter);
    row.put("observed_at", Timestamp.from(AT.plusSeconds(seconds)));
    row.put("register_value", new BigDecimal(value));
    row.put("unit", "m3");
    return row;
  }

  private Map<String, Object> retained(int seconds, String value, FinanceEvidence f) {
    var row = evidence(f);
    row.putAll(reading(seconds, value));
    row.put("reading_id", seconds == 60 ? target : UUID.randomUUID());
    row.put("consistent", true);
    // The SQL projection is true for an imported revision without a correction origin.
    row.put("rollover_lineage", true);
    row.put("recorded_at", Timestamp.from(AT.plusSeconds(600)));
    return row;
  }

  private ResultSet result(Map<String, Object> values) throws SQLException {
    var rs = mock(ResultSet.class);
    when(rs.getObject(anyString(), eq(UUID.class))).thenAnswer(i -> values.get(i.getArgument(0)));
    when(rs.getObject(anyString())).thenAnswer(i -> values.get(i.getArgument(0)));
    when(rs.getString(anyString())).thenAnswer(i -> (String) values.get(i.getArgument(0)));
    when(rs.getTimestamp(anyString())).thenAnswer(i -> (Timestamp) values.get(i.getArgument(0)));
    when(rs.getBigDecimal(anyString())).thenAnswer(i -> (BigDecimal) values.get(i.getArgument(0)));
    when(rs.getBytes(anyString())).thenAnswer(i -> (byte[]) values.get(i.getArgument(0)));
    when(rs.getInt(anyString()))
        .thenAnswer(i -> ((Number) values.get(i.getArgument(0))).intValue());
    when(rs.getBoolean(anyString()))
        .thenAnswer(i -> Boolean.TRUE.equals(values.get(i.getArgument(0))));
    return rs;
  }

  @BeforeEach
  void setup() throws Exception {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    repository = new ReadingSnapshotReadRepositoryAdapter(jdbc, JsonMapper.builder().build());
    cycle = cycle(60, "10", 120, "20");
    retained.add(retained(60, "10", ordinary));
    retained.add(retained(120, "20", cycle));
    retained.add(retained(300, "40", cycle(240, "30", 300, "40")));
    when(jdbc.getJdbcOperations()).thenReturn(raw);
    when(jdbc.query(
            startsWith("SELECT meter_id,observed_at"),
            any(SqlParameterSource.class),
            org.mockito.ArgumentMatchers.<RowMapper<Object>>any()))
        .thenAnswer(
            i -> List.of(((RowMapper<?>) i.getArgument(2)).mapRow(result(reading(60, "10")), 0)));
    doAnswer(
            i -> {
              String sql = i.getArgument(0);
              RowCallbackHandler callback = i.getArgument(2);
              if (sql.contains("FROM finance_meter WHERE")) {
                var m = new HashMap<String, Object>();
                m.put("id", meter);
                m.put("utility", "WATER");
                m.put("unit", "m3");
                m.put("register_identity", "water");
                m.put("normalized_identity", "water");
                m.put("register_limit", new BigDecimal("100"));
                callback.processRow(result(m));
              } else if (sql.contains("FROM finance_meter_assignment")) {
                var a = new HashMap<String, Object>();
                a.put("id", UUID.randomUUID());
                a.put("meter_id", meter);
                a.put("room_id", room);
                a.put("utility", "WATER");
                a.put("effective_from", Timestamp.from(AT.minusSeconds(1)));
                a.put("effective_to", null);
                callback.processRow(result(a));
              } else if (sql.contains("WITH points")) {
                callback.processRow(result(reading(0, "1")));
                callback.processRow(result(reading(120, "20")));
              } else if (sql.contains("DISTINCT ON(meter_id)")) {
                callback.processRow(result(reading(300, "40")));
              } else if (sql.contains("finance_reading_revision")) {
                var times =
                    (Collection<?>) ((MapSqlParameterSource) i.getArgument(1)).getValue("times");
                for (var row : retained)
                  if (times.contains(row.get("observed_at"))) callback.processRow(result(row));
              } else throw new AssertionError("Unexpected snapshot query: " + sql);
              return null;
            })
        .when(jdbc)
        .query(anyString(), any(SqlParameterSource.class), any(RowCallbackHandler.class));
    doAnswer(
            i -> {
              ((RowCallbackHandler) i.getArgument(2)).processRow(result(evidence(source)));
              return null;
            })
        .when(raw)
        .query(anyString(), any(PreparedStatementSetter.class), any(RowCallbackHandler.class));
  }

  private SourceRow replacement() {
    return new SourceRow(
        new MeterReadingPolicy.Reading(meter, AT.plusSeconds(60), new BigDecimal("10"), "m3"),
        source.id());
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void retainedNeighborFullCycleSurvivesAnIncreasingRegisterAndUnrelatedLatestProofIsExcluded() {
    var snapshot = repository.readForCorrection(List.of(replacement()), target);
    assertThat(snapshot.rollovers()).containsOnlyKeys(cycle.id());
    assertThat(snapshot.availableEvidence()).contains(cycle.id());
    var validation =
        new ReadingCorrectionPolicy(Clock.fixed(AT.plusSeconds(1000), ZoneOffset.UTC))
            .validate(replacement().reading(), replacement(), snapshot);
    assertThat(validation.ready()).isTrue();
    assertThat(validation.consumption())
        .extracting(c -> c.quantity().intValueExact())
        .containsExactly(9, 110);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void corruptedRetainedProofCannotBecomeAnOrdinaryNoRolloverInterval() {
    retained.get(1).put("content", "changed bytes".getBytes(StandardCharsets.UTF_8));
    assertThatThrownBy(() -> repository.readForCorrection(List.of(replacement()), target))
        .isInstanceOfSatisfying(
            CorrectionContextUnavailableException.class,
            error ->
                assertThat(error.problem()).isEqualTo(CorrectionContextProblem.EVIDENCE_INTEGRITY));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void removedTargetFullCycleRemainsAvailableRatherThanDisappearingWithTheExcludedRow() {
    var oldCycle = cycle(0, "1", 60, "10");
    retained.set(0, retained(60, "10", oldCycle));
    retained.set(1, retained(120, "20", ordinary));
    var snapshot = repository.readForCorrection(List.of(replacement()), target);
    assertThat(snapshot.rollovers()).containsOnlyKeys(oldCycle.id());
    var validation =
        new ReadingCorrectionPolicy(Clock.fixed(AT.plusSeconds(1000), ZoneOffset.UTC))
            .validate(replacement().reading(), replacement(), snapshot);
    assertThat(validation.ready()).isTrue();
    assertThat(validation.consumption())
        .extracting(c -> c.quantity().intValueExact())
        .containsExactly(109, 10);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void opaqueCurrentCorrectionEvidenceDoesNotCertifyAbsenceOfAnOlderCycle() {
    retained.set(1, retained(120, "20", source));
    assertThatThrownBy(() -> repository.readForCorrection(List.of(replacement()), target))
        .isInstanceOfSatisfying(
            CorrectionContextUnavailableException.class,
            error ->
                assertThat(error.problem())
                    .isEqualTo(CorrectionContextProblem.EVIDENCE_PURPOSE_UNSUPPORTED));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void aRetainedProofOnACorrectedRevisionWithoutAMatchingCorrectionOriginIsRefused() {
    // ROLL-1: a corrected revision may keep a ROLLOVER proof only next to a matching CORRECTION
    // origin; any other lineage never certifies the cycle.
    retained.get(1).put("rollover_lineage", false);
    assertThatThrownBy(() -> repository.readForCorrection(List.of(replacement()), target))
        .isInstanceOfSatisfying(
            CorrectionContextUnavailableException.class,
            error ->
                assertThat(error.problem())
                    .isEqualTo(CorrectionContextProblem.EVIDENCE_PURPOSE_UNSUPPORTED));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void malformedRetainedRolloverAndMissingCanonicalContextAreTypedUnavailable() {
    retained.set(1, retained(120, "20", file(FinanceEvidence.Kind.ROLLOVER, "{}")));
    assertThatThrownBy(() -> repository.readForCorrection(List.of(replacement()), target))
        .isInstanceOfSatisfying(
            CorrectionContextUnavailableException.class,
            error ->
                assertThat(error.problem())
                    .isEqualTo(CorrectionContextProblem.ROLLOVER_PROOF_UNAVAILABLE));
    retained.remove(1);
    assertThatThrownBy(() -> repository.readForCorrection(List.of(replacement()), target))
        .isInstanceOfSatisfying(
            CorrectionContextUnavailableException.class,
            error ->
                assertThat(error.problem())
                    .isEqualTo(CorrectionContextProblem.CURRENT_REVISION_UNAVAILABLE));
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-002-06")
  void ordinaryImportSnapshotDoesNotAdoptRetainedNeighborProofs() {
    var snapshot = repository.readFor(List.of(replacement()));
    assertThat(snapshot.rollovers()).isEmpty();
  }
}
