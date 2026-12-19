package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus;
import vn.edu.hust.dmhust.modules.application.domain.StayRange;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;

/** Application writes through JDBC (changesets application-002 and 003). */
@Repository
public class ApplicationWriteRepositoryAdapter implements ApplicationWriteRepository {

  private static final String COLUMNS =
      "id, reference, intake_id, student_account_id, status, stay_start, stay_end, preferences,"
          + " claims_disability, claims_hardship, declaration_accepted, submitted_at,"
          + " application_time, revision, allocated_at, withdrawn_at, withdrawal_reason";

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
            + " application_time = ?, revision = ?, withdrawn_at = ?, withdrawal_reason = ?"
            + " WHERE id = ?",
        a.status().name(),
        d.stay().start(),
        d.stay().end(),
        d.preferences(),
        d.claimsDisability(),
        d.claimsHardship(),
        ts(a.applicationTime()),
        a.revision(),
        ts(a.withdrawnAt()),
        a.withdrawalReason(),
        a.id());
    if (newRevisionRow) {
      revisionRow(a, changedBy);
    }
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
