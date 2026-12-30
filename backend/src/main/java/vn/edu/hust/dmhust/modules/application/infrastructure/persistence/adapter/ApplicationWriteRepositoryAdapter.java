package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.application.domain.Appeal;
import vn.edu.hust.dmhust.modules.application.domain.AppealFile;
import vn.edu.hust.dmhust.modules.application.domain.AppealStatus;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus;
import vn.edu.hust.dmhust.modules.application.domain.EvidenceRef;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;
import vn.edu.hust.dmhust.modules.application.domain.ReviewResult;
import vn.edu.hust.dmhust.modules.application.domain.StayRange;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;

/** Application, review and appeal writes through JDBC (changesets application-002 to 005, 009). */
@Repository
public class ApplicationWriteRepositoryAdapter implements ApplicationWriteRepository {

  private static final String COLUMNS =
      "id, reference, intake_id, student_account_id, status, stay_start, stay_end, preferences,"
          + " claims_disability, claims_hardship, declaration_accepted, submitted_at,"
          + " application_time, revision, allocated_at, withdrawn_at, withdrawal_reason";

  private static final String A_COLUMNS =
      Arrays.stream(COLUMNS.split(","))
          .map(c -> "a." + c.strip())
          .collect(Collectors.joining(", "));

  private static final String REVIEW_COLUMNS =
      "id, application_id, application_revision, decision, reason, disability_point,"
          + " hardship_point, evidence_refs, via_appeal_id, decided_by, decided_at,"
          + " appeal_open_until";

  private static final String APPEAL_COLUMNS =
      "id, application_id, rejection_review_id, reason, filed_at, status, decision_note,"
          + " decided_by, decided_at";

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Statuses that count as active, with {@code allocated_at IS NULL} for Approved (002-05). */
  static final String ACTIVE =
      "(a.status IN ('SUBMITTED', 'UNDER_REVIEW')"
          + " OR (a.status = 'APPROVED' AND a.allocated_at IS NULL))";

  private final JdbcOperations jdbc;

  public ApplicationWriteRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String nextReference(int year) {
    Long next = jdbc.queryForObject("SELECT nextval('application_reference_seq')", Long.class);
    return String.format("APP-%d-%06d", year, next);
  }

  @Override
  public Optional<Application> findForUpdate(UUID id) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM accommodation_application WHERE id = ? FOR UPDATE",
            (rs, n) -> application(rs),
            id)
        .stream()
        .findFirst();
  }

  @Override
  public Optional<Owner> owner(UUID id) {
    return jdbc
        .query(
            "SELECT student_account_id, intake_id FROM accommodation_application WHERE id = ?",
            (rs, n) -> new Owner(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class)),
            id)
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F13-002 AC-S2-F13-002-05
  @Override
  public boolean activeExists(UUID intakeId, UUID studentAccountId, UUID exceptId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM accommodation_application a"
                + " WHERE a.intake_id = ? AND a.student_account_id = ? AND a.id IS DISTINCT FROM ?"
                + " AND "
                + ACTIVE
                + ")",
            Boolean.class,
            intakeId,
            studentAccountId,
            exceptId));
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-04
  @Override
  public List<UUID> approvedInOpenWindow(UUID studentAccountId, Instant at) {
    return jdbc.query(
        "SELECT a.id FROM accommodation_application a JOIN intake i ON i.id = a.intake_id"
            + " WHERE a.student_account_id = ? AND a.status = 'APPROVED'"
            + " AND a.allocated_at IS NULL AND i.cancelled_at IS NULL"
            + " AND i.opens_at <= ? AND i.closes_at > ? ORDER BY a.id",
        (rs, n) -> rs.getObject(1, UUID.class),
        studentAccountId,
        ts(at),
        ts(at));
  }

  // TRACE: US-S2-F13-002 AC-S2-F13-002-09
  @Override
  public boolean pendingAppealExists(UUID intakeId, UUID studentAccountId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM application_appeal p"
                + " JOIN accommodation_application a ON a.id = p.application_id"
                + " WHERE a.intake_id = ? AND a.student_account_id = ? AND p.status = 'PENDING')",
            Boolean.class,
            intakeId,
            studentAccountId));
  }

  @Override
  public void create(Application a, UUID changedBy) {
    ApplicationDetails d = a.details();
    jdbc.update(
        "INSERT INTO accommodation_application ("
            + COLUMNS
            + ")"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        a.id(),
        a.reference(),
        a.intakeId(),
        a.studentAccountId(),
        a.status().name(),
        d.stay().start(),
        d.stay().end(),
        d.preferences(),
        d.claimsDisability(),
        d.claimsHardship(),
        a.declarationAccepted(),
        ts(a.submittedAt()),
        ts(a.applicationTime()),
        a.revision(),
        ts(a.allocatedAt()),
        ts(a.withdrawnAt()),
        a.withdrawalReason());
    revisionRow(a, changedBy);
  }

  @Override
  public void save(Application a, UUID changedBy, boolean newRevisionRow) {
    ApplicationDetails d = a.details();
    jdbc.update(
        "UPDATE accommodation_application SET status = ?, stay_start = ?, stay_end = ?,"
            + " preferences = ?, claims_disability = ?, claims_hardship = ?,"
            + " application_time = ?, revision = ?, allocated_at = ?, withdrawn_at = ?,"
            + " withdrawal_reason = ?"
            + " WHERE id = ?",
        a.status().name(),
        d.stay().start(),
        d.stay().end(),
        d.preferences(),
        d.claimsDisability(),
        d.claimsHardship(),
        ts(a.applicationTime()),
        a.revision(),
        ts(a.allocatedAt()),
        ts(a.withdrawnAt()),
        a.withdrawalReason(),
        a.id());
    if (newRevisionRow) {
      revisionRow(a, changedBy);
    }
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  @Override
  public void saveRejectedBatch(List<Application> applications) {
    Objects.requireNonNull(applications, "applications");
    if (applications.isEmpty()) {
      return;
    }
    int n = applications.size();
    UUID[] ids = new UUID[n];
    String[] statuses = new String[n];
    Long[] revisions = new Long[n];
    for (int i = 0; i < n; i++) {
      Application a = Objects.requireNonNull(applications.get(i), "application");
      if (a.status() != ApplicationStatus.REJECTED) {
        throw new IllegalArgumentException(
            "Expected REJECTED application for batch update: " + a.id());
      }
      ids[i] = a.id();
      statuses[i] = a.status().name();
      revisions[i] = a.revision();
    }
    jdbc.execute(
        (ConnectionCallback<Void>)
            connection -> {
              try (PreparedStatement ps =
                  connection.prepareStatement(
                      "UPDATE accommodation_application a"
                          + " SET status = u.status, revision = u.revision"
                          + " FROM UNNEST(?::uuid[], ?::text[], ?::bigint[])"
                          + " AS u(id, status, revision)"
                          + " WHERE a.id = u.id")) {
                ps.setArray(1, connection.createArrayOf("uuid", ids));
                ps.setArray(2, connection.createArrayOf("text", statuses));
                ps.setArray(3, connection.createArrayOf("bigint", revisions));
                int updated = ps.executeUpdate();
                if (updated != n) {
                  throw new IllegalStateException(
                      "Expected " + n + " updated applications, got " + updated);
                }
              }
              return null;
            });
  }

  @Override
  public Optional<Instant> reviewDeadline(UUID intakeId) {
    return intakeInstant("SELECT review_deadline FROM intake WHERE id = ?", intakeId);
  }

  @Override
  public Optional<Instant> closesAt(UUID intakeId) {
    return intakeInstant("SELECT closes_at FROM intake WHERE id = ?", intakeId);
  }

  @Override
  public Optional<Instant> allocationClosesAt(UUID intakeId) {
    return intakeInstant("SELECT allocation_closes_at FROM intake WHERE id = ?", intakeId);
  }

  private Optional<Instant> intakeInstant(String sql, UUID intakeId) {
    return jdbc
        .query(
            sql,
            (rs, n) -> Optional.ofNullable(rs.getTimestamp(1)).map(Timestamp::toInstant),
            intakeId)
        .stream()
        .findFirst()
        .flatMap(d -> d);
  }

  @Override
  public void createReview(ReviewDecision r) {
    jdbc.update(
        "INSERT INTO application_review ("
            + REVIEW_COLUMNS
            + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)",
        r.id(),
        r.applicationId(),
        r.applicationRevision(),
        r.result().name(),
        r.reason(),
        r.disabilityPoint(),
        r.hardshipPoint(),
        refsJson(r.evidenceRefs()),
        r.viaAppealId(),
        r.decidedBy(),
        ts(r.decidedAt()),
        ts(r.appealOpenUntil()));
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  @Override
  public void createReviewsBatch(List<ReviewDecision> reviews) {
    Objects.requireNonNull(reviews, "reviews");
    if (reviews.isEmpty()) {
      return;
    }
    int n = reviews.size();
    UUID[] ids = new UUID[n];
    UUID[] applicationIds = new UUID[n];
    Long[] applicationRevisions = new Long[n];
    String[] decisions = new String[n];
    String[] reasons = new String[n];
    Short[] disabilityPoints = new Short[n];
    Short[] hardshipPoints = new Short[n];
    String[] evidenceRefs = new String[n];
    UUID[] viaAppealIds = new UUID[n];
    UUID[] decidedBys = new UUID[n];
    Timestamp[] decidedAts = new Timestamp[n];
    Timestamp[] appealOpenUntils = new Timestamp[n];
    for (int i = 0; i < n; i++) {
      ReviewDecision r = Objects.requireNonNull(reviews.get(i), "review");
      ids[i] = r.id();
      applicationIds[i] = r.applicationId();
      applicationRevisions[i] = r.applicationRevision();
      decisions[i] = r.result().name();
      reasons[i] = r.reason();
      disabilityPoints[i] = (short) r.disabilityPoint();
      hardshipPoints[i] = (short) r.hardshipPoint();
      evidenceRefs[i] = refsJson(r.evidenceRefs());
      viaAppealIds[i] = r.viaAppealId();
      decidedBys[i] = r.decidedBy();
      decidedAts[i] = ts(r.decidedAt());
      appealOpenUntils[i] = ts(r.appealOpenUntil());
    }
    jdbc.execute(
        (ConnectionCallback<Void>)
            connection -> {
              try (PreparedStatement ps =
                  connection.prepareStatement(
                      "INSERT INTO application_review ("
                          + REVIEW_COLUMNS
                          + ") SELECT u.id, u.application_id, u.application_revision, u.decision,"
                          + " u.reason, u.disability_point, u.hardship_point,"
                          + " u.evidence_refs::jsonb, u.via_appeal_id, u.decided_by, u.decided_at,"
                          + " u.appeal_open_until"
                          + " FROM UNNEST(?::uuid[], ?::uuid[], ?::bigint[], ?::text[], ?::text[],"
                          + " ?::smallint[], ?::smallint[], ?::text[], ?::uuid[], ?::uuid[],"
                          + " ?::timestamptz[], ?::timestamptz[]) AS u("
                          + REVIEW_COLUMNS
                          + ")")) {
                ps.setArray(1, connection.createArrayOf("uuid", ids));
                ps.setArray(2, connection.createArrayOf("uuid", applicationIds));
                ps.setArray(3, connection.createArrayOf("bigint", applicationRevisions));
                ps.setArray(4, connection.createArrayOf("text", decisions));
                ps.setArray(5, connection.createArrayOf("text", reasons));
                ps.setArray(6, connection.createArrayOf("int2", disabilityPoints));
                ps.setArray(7, connection.createArrayOf("int2", hardshipPoints));
                ps.setArray(8, connection.createArrayOf("text", evidenceRefs));
                ps.setArray(9, connection.createArrayOf("uuid", viaAppealIds));
                ps.setArray(10, connection.createArrayOf("uuid", decidedBys));
                ps.setArray(11, connection.createArrayOf("timestamptz", decidedAts));
                ps.setArray(12, connection.createArrayOf("timestamptz", appealOpenUntils));
                ps.executeUpdate();
              }
              return null;
            });
  }

  @Override
  public Optional<ReviewDecision> latestReview(UUID applicationId) {
    return jdbc
        .query(
            "SELECT "
                + REVIEW_COLUMNS
                + " FROM application_review WHERE application_id = ?"
                + " ORDER BY application_revision DESC, decided_at DESC LIMIT 1",
            (rs, n) -> review(rs),
            applicationId)
        .stream()
        .findFirst();
  }

  // TRACE: US-S2-F13-008 AC-S2-F13-008-01
  @Override
  public boolean appealExists(UUID reviewId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM application_appeal WHERE rejection_review_id = ?)",
            Boolean.class,
            reviewId));
  }

  @Override
  public Optional<Appeal> findAppealForUpdate(UUID appealId) {
    return jdbc
        .query(
            "SELECT " + APPEAL_COLUMNS + " FROM application_appeal WHERE id = ? FOR UPDATE",
            (rs, n) -> appeal(rs),
            appealId)
        .stream()
        .findFirst();
  }

  @Override
  public Optional<UUID> appealApplication(UUID appealId) {
    return jdbc
        .query(
            "SELECT application_id FROM application_appeal WHERE id = ?",
            (rs, n) -> rs.getObject(1, UUID.class),
            appealId)
        .stream()
        .findFirst();
  }

  @Override
  public void createAppeal(Appeal p) {
    jdbc.update(
        "INSERT INTO application_appeal ("
            + APPEAL_COLUMNS
            + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        p.id(),
        p.applicationId(),
        p.rejectionReviewId(),
        p.reason(),
        ts(p.filedAt()),
        p.status().name(),
        p.decisionNote(),
        p.decidedBy(),
        ts(p.decidedAt()));
  }

  // TRACE: US-S2-F13-008 AC-S2-F13-008-02
  @Override
  public void createAppealFiles(Appeal appeal, List<AppealFile> files) {
    for (AppealFile f : files) {
      byte[] content = f.content();
      jdbc.update(
          "INSERT INTO application_appeal_file (id, appeal_id, content, content_type, size_bytes,"
              + " sha256, uploaded_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
          f.id(),
          appeal.id(),
          content,
          f.contentType(),
          content.length,
          f.sha256(),
          ts(appeal.filedAt()));
    }
  }

  @Override
  public void saveAppeal(Appeal p) {
    jdbc.update(
        "UPDATE application_appeal SET status = ?, decision_note = ?, decided_by = ?,"
            + " decided_at = ? WHERE id = ?",
        p.status().name(),
        p.decisionNote(),
        p.decidedBy(),
        ts(p.decidedAt()),
        p.id());
  }

  /** Creates, locks and advances the single counter row; the row stays locked until commit. */
  private static final String ADVANCE_POSITION =
      "INSERT INTO application_outcome_sequence (id, last_position) VALUES (1, ?)"
          + " ON CONFLICT (id) DO UPDATE"
          + " SET last_position = application_outcome_sequence.last_position"
          + " + EXCLUDED.last_position"
          + " RETURNING last_position";

  // TRACE: US-S2-F13-009 AC-S2-F13-009-04
  @Override
  public void createOutcomes(List<ApplicationOutcome> outcomes) {
    if (outcomes.isEmpty()) {
      return;
    }
    Long last = jdbc.queryForObject(ADVANCE_POSITION, Long.class, outcomes.size());
    long position = Objects.requireNonNull(last, "last position") - outcomes.size();
    for (ApplicationOutcome o : outcomes) {
      position++;
      jdbc.update(
          "INSERT INTO application_outcome (position, event_id, kind, student_account_id,"
              + " record_type, record_ref, recorded_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
          position,
          o.eventId(),
          o.kind().name(),
          o.studentAccountId(),
          o.kind().recordType(),
          o.recordId().toString(),
          ts(o.recordedAt()));
    }
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  @Override
  public List<Overdue> overdueForUpdate(Instant now, int limit) {
    return jdbc.query(
        "SELECT "
            + A_COLUMNS
            + ", i.review_deadline FROM accommodation_application a"
            + " JOIN intake i ON i.id = a.intake_id"
            + " WHERE a.status IN ('SUBMITTED', 'UNDER_REVIEW') AND i.review_deadline <= ?"
            + " ORDER BY i.review_deadline, a.submitted_at, a.id LIMIT ?"
            + " FOR UPDATE OF a SKIP LOCKED",
        (rs, n) -> new Overdue(application(rs), instant(rs, "review_deadline")),
        ts(now),
        limit);
  }

  private static String refsJson(List<EvidenceRef> refs) {
    var array = JSON.createArrayNode();
    for (EvidenceRef ref : refs) {
      array.addObject().put("fileId", ref.fileId().toString()).put("version", ref.version());
    }
    return JSON.writeValueAsString(array);
  }

  private static List<EvidenceRef> refs(String json) {
    List<EvidenceRef> refs = new ArrayList<>();
    if (json != null) {
      for (JsonNode node : JSON.readTree(json)) {
        refs.add(
            new EvidenceRef(
                UUID.fromString(node.get("fileId").asString()), node.get("version").asInt()));
      }
    }
    return refs;
  }

  static ReviewDecision review(ResultSet rs) throws SQLException {
    return new ReviewDecision(
        rs.getObject("id", UUID.class),
        rs.getObject("application_id", UUID.class),
        rs.getLong("application_revision"),
        ReviewResult.valueOf(rs.getString("decision")),
        rs.getString("reason"),
        rs.getInt("disability_point"),
        rs.getInt("hardship_point"),
        refs(rs.getString("evidence_refs")),
        rs.getObject("via_appeal_id", UUID.class),
        rs.getObject("decided_by", UUID.class),
        instant(rs, "decided_at"),
        instant(rs, "appeal_open_until"));
  }

  private static Appeal appeal(ResultSet rs) throws SQLException {
    return Appeal.restore(
        rs.getObject("id", UUID.class),
        rs.getObject("application_id", UUID.class),
        rs.getObject("rejection_review_id", UUID.class),
        rs.getString("reason"),
        instant(rs, "filed_at"),
        AppealStatus.valueOf(rs.getString("status")),
        rs.getString("decision_note"),
        rs.getObject("decided_by", UUID.class),
        instant(rs, "decided_at"));
  }

  private void revisionRow(Application a, UUID changedBy) {
    ApplicationDetails d = a.details();
    jdbc.update(
        "INSERT INTO application_revision (id, application_id, revision, changed_at, changed_by,"
            + " stay_start, stay_end, preferences, claims_disability, claims_hardship)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        UUID.randomUUID(),
        a.id(),
        a.revision(),
        ts(a.applicationTime()),
        changedBy,
        d.stay().start(),
        d.stay().end(),
        d.preferences(),
        d.claimsDisability(),
        d.claimsHardship());
  }

  private static Application application(ResultSet rs) throws SQLException {
    return Application.restore(
        rs.getObject("id", UUID.class),
        rs.getString("reference"),
        rs.getObject("intake_id", UUID.class),
        rs.getObject("student_account_id", UUID.class),
        rs.getBoolean("declaration_accepted"),
        instant(rs, "submitted_at"),
        ApplicationStatus.valueOf(rs.getString("status")),
        new ApplicationDetails(
            new StayRange(
                rs.getObject("stay_start", java.time.LocalDate.class),
                rs.getObject("stay_end", java.time.LocalDate.class)),
            rs.getString("preferences"),
            rs.getBoolean("claims_disability"),
            rs.getBoolean("claims_hardship")),
        instant(rs, "application_time"),
        rs.getLong("revision"),
        instant(rs, "allocated_at"),
        instant(rs, "withdrawn_at"),
        rs.getString("withdrawal_reason"));
  }

  static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }

  private static Timestamp ts(Instant instant) {
    return instant == null ? null : Timestamp.from(instant);
  }
}
