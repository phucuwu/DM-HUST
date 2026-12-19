package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import static vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter.ApplicationWriteRepositoryAdapter.instant;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.application.application.port.read.AppealRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationReviewRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationRevisionRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ApplicationSummaryRow;
import vn.edu.hust.dmhust.modules.application.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationRow;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;

/** Staff reads of applications and appeals through JDBC. */
@Repository
public class StaffApplicationReadRepositoryAdapter implements StaffApplicationReadRepository {

  private static final String FROM =
      " FROM accommodation_application a JOIN intake i ON i.id = a.intake_id"
          + " LEFT JOIN student s ON s.account_id = a.student_account_id";

  private static final String SUMMARY =
      "SELECT a.id, a.reference, a.intake_id, i.name AS intake_name, a.student_account_id,"
          + " s.student_id, s.full_name AS student_name, a.status,"
          + " a.allocated_at IS NOT NULL AS allocated, a.stay_start, a.stay_end,"
          + " a.claims_disability, a.claims_hardship, a.submitted_at, a.application_time,"
          + " a.revision, a.preferences, a.withdrawn_at, a.withdrawal_reason"
          + FROM;

  private static final String APPEAL =
      "SELECT p.id, p.application_id, a.reference, s.full_name AS student_name,"
          + " p.rejection_review_id, p.reason, p.filed_at, p.status, p.decision_note,"
          + " p.decided_by, p.decided_at FROM application_appeal p"
          + " JOIN accommodation_application a ON a.id = p.application_id"
          + " LEFT JOIN student s ON s.account_id = a.student_account_id";

  private final JdbcOperations jdbc;

  public StaffApplicationReadRepositoryAdapter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-06
  @Override
  public ReadSlice<ApplicationSummaryRow> applications(
      UUID intakeId, String status, long offset, int size) {
    StringBuilder where = new StringBuilder(" WHERE true");
    List<Object> args = new ArrayList<>();
    if (intakeId != null) {
      where.append(" AND a.intake_id = ?");
      args.add(intakeId);
    }
    if (status != null) {
      where.append(" AND a.status = ?");
      args.add(status);
    }
    Long total = jdbc.queryForObject("SELECT count(*)" + FROM + where, Long.class, args.toArray());
    List<Object> page = new ArrayList<>(args);
    page.add(size);
    page.add(offset);
    List<ApplicationSummaryRow> items =
        jdbc.query(
            SUMMARY + where + " ORDER BY a.submitted_at ASC, a.reference ASC LIMIT ? OFFSET ?",
            (rs, n) -> summary(rs),
            page.toArray());
    return new ReadSlice<>(items, total == null ? 0 : total);
  }

  @Override
  public Optional<StaffApplicationRow> application(UUID id) {
    return jdbc.query(SUMMARY + " WHERE a.id = ?", (rs, n) -> detail(rs), id).stream().findFirst();
  }

  // TRACE: US-S2-F13-008 AC-S2-F13-008-04
  @Override
  public ReadSlice<AppealRow> appeals(String status, long offset, int size) {
    String where = status == null ? "" : " WHERE p.status = ?";
    Object[] filter = status == null ? new Object[0] : new Object[] {status};
    Long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM application_appeal p" + where, Long.class, filter);
    List<Object> args = new ArrayList<>(List.of(filter));
    args.add(size);
    args.add(offset);
    List<AppealRow> items =
        jdbc.query(
            APPEAL + where + " ORDER BY p.filed_at ASC, p.id ASC LIMIT ? OFFSET ?",
            (rs, n) -> appeal(rs),
            args.toArray());
    return new ReadSlice<>(items, total == null ? 0 : total);
  }

  @Override
  public Optional<AppealRow> appeal(UUID id) {
    return jdbc.query(APPEAL + " WHERE p.id = ?", (rs, n) -> appeal(rs), id).stream().findFirst();
  }

  private StaffApplicationRow detail(ResultSet rs) throws SQLException {
    UUID id = rs.getObject("id", UUID.class);
    List<ApplicationRevisionRow> revisions =
        jdbc.query(
            "SELECT revision, changed_at, stay_start, stay_end, preferences, claims_disability,"
                + " claims_hardship FROM application_revision WHERE application_id = ?"
                + " ORDER BY revision",
            (r, n) ->
                new ApplicationRevisionRow(
                    r.getLong("revision"),
                    instant(r, "changed_at"),
                    r.getObject("stay_start", LocalDate.class),
                    r.getObject("stay_end", LocalDate.class),
                    r.getString("preferences"),
                    r.getBoolean("claims_disability"),
                    r.getBoolean("claims_hardship")),
            id);
    List<ApplicationReviewRow> reviews =
        jdbc.query(
            "SELECT * FROM application_review WHERE application_id = ?"
                + " ORDER BY application_revision, decided_at",
            (r, n) -> review(ApplicationWriteRepositoryAdapter.review(r)),
            id);
    AppealRow appeal =
        jdbc
            .query(
                APPEAL + " WHERE p.application_id = ? ORDER BY p.filed_at DESC, p.id DESC LIMIT 1",
                (r, n) -> appeal(r),
                id)
            .stream()
            .findFirst()
            .orElse(null);
    return new StaffApplicationRow(
        summary(rs),
        rs.getString("preferences"),
        instant(rs, "withdrawn_at"),
        rs.getString("withdrawal_reason"),
        revisions,
        reviews,
        appeal);
  }

  private static ApplicationReviewRow review(ReviewDecision d) {
    return new ApplicationReviewRow(
        d.id(),
        d.applicationRevision(),
        d.result().name(),
        d.reason(),
        d.disabilityPoint(),
        d.hardshipPoint(),
        d.evidenceRefs(),
        d.decidedBy(),
        d.decidedAt(),
        d.appealOpenUntil(),
        d.viaAppealId());
  }

  private static ApplicationSummaryRow summary(ResultSet rs) throws SQLException {
    return new ApplicationSummaryRow(
        rs.getObject("id", UUID.class),
        rs.getString("reference"),
        rs.getObject("intake_id", UUID.class),
        rs.getString("intake_name"),
        rs.getObject("student_account_id", UUID.class),
        rs.getString("student_id"),
        rs.getString("student_name"),
        rs.getString("status"),
        rs.getBoolean("allocated"),
        rs.getObject("stay_start", LocalDate.class),
        rs.getObject("stay_end", LocalDate.class),
        rs.getBoolean("claims_disability"),
        rs.getBoolean("claims_hardship"),
        instant(rs, "submitted_at"),
        instant(rs, "application_time"),
        rs.getLong("revision"));
  }

  private static AppealRow appeal(ResultSet rs) throws SQLException {
    return new AppealRow(
        rs.getObject("id", UUID.class),
        rs.getObject("application_id", UUID.class),
        rs.getString("reference"),
        rs.getString("student_name"),
        rs.getObject("rejection_review_id", UUID.class),
        rs.getString("reason"),
        instant(rs, "filed_at"),
        rs.getString("status"),
        rs.getString("decision_note"),
        rs.getObject("decided_by", UUID.class),
        instant(rs, "decided_at"));
  }
}
