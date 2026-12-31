package vn.edu.hust.dmhust.modules.application.infrastructure.persistence.adapter;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcOperations;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;

/** Writes a batch of overdue rejections with one {@code UNNEST} statement per table. */
final class ApplicationBatchWriter {

  private final JdbcOperations jdbc;

  ApplicationBatchWriter(JdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  void saveRejected(List<Application> applications) {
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

  // TRACE: US-S2-F13-005 AC-S2-F13-005-08
  void createReviews(List<ReviewDecision> reviews) {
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
      evidenceRefs[i] = EvidenceRefsJson.write(r.evidenceRefs());
      viaAppealIds[i] = r.viaAppealId();
      decidedBys[i] = r.decidedBy();
      decidedAts[i] = Timestamp.from(r.decidedAt());
      appealOpenUntils[i] =
          r.appealOpenUntil() == null ? null : Timestamp.from(r.appealOpenUntil());
    }
    jdbc.execute(
        (ConnectionCallback<Void>)
            connection -> {
              try (PreparedStatement ps =
                  connection.prepareStatement(
                      "INSERT INTO application_review ("
                          + ApplicationWriteRepositoryAdapter.REVIEW_COLUMNS
                          + ") SELECT u.id, u.application_id, u.application_revision, u.decision,"
                          + " u.reason, u.disability_point, u.hardship_point,"
                          + " u.evidence_refs::jsonb, u.via_appeal_id, u.decided_by, u.decided_at,"
                          + " u.appeal_open_until"
                          + " FROM UNNEST(?::uuid[], ?::uuid[], ?::bigint[], ?::text[], ?::text[],"
                          + " ?::smallint[], ?::smallint[], ?::text[], ?::uuid[], ?::uuid[],"
                          + " ?::timestamptz[], ?::timestamptz[]) AS u("
                          + ApplicationWriteRepositoryAdapter.REVIEW_COLUMNS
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
}
