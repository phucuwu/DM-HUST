package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentProfileReadRepository;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.entity.StudentEntity;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.jpa.StudentJpaRepository;

/** Read-only adapter for {@link StudentProfileReadRepository}. */
@Repository
public class StudentProfileReadRepositoryAdapter implements StudentProfileReadRepository {

  private static final String ACTIVE_ACCOUNT =
      "EXISTS (SELECT 1 FROM account_directory d WHERE d.account_id = student.account_id"
          + " AND d.is_active)";

  private final StudentJpaRepository jpa;
  private final NamedParameterJdbcTemplate jdbc;

  public StudentProfileReadRepositoryAdapter(
      StudentJpaRepository jpa, NamedParameterJdbcTemplate jdbc) {
    this.jpa = jpa;
    this.jdbc = jdbc;
  }

  @Override
  public Optional<ProfileRow> find(UUID accountId) {
    return jpa.findByAccountId(accountId).map(StudentEntity::toRow);
  }

  @Override
  public Optional<ProfileStatus> statusOf(UUID accountId) {
    return jpa.findByAccountId(accountId).map(StudentEntity::getProfileStatus);
  }

  @Override
  public Optional<Instant> historyLastViewedAt(UUID accountId) {
    return jpa.findByAccountId(accountId)
        .map(StudentEntity::getHistoryLastViewedAt)
        .filter(java.util.Objects::nonNull);
  }

  /**
   * PENDING profiles of Active accounts, oldest submission first, account id as tie-breaker. An
   * archived (Inactive) student's profile leaves the queue and returns unchanged on reactivation
   * (S1-F02 T098; AC-S1-F03-004-08, approved D-1d).
   */
  // TRACE: US-S1-F03-004 AC-S1-F03-004-08
  @Override
  public List<ProfileRow> pending(int page, int size) {
    return jdbc.query(
        "SELECT "
            + StudentRowMappers.PROFILE_COLUMNS
            + " FROM student WHERE profile_status = 'PENDING' AND "
            + ACTIVE_ACCOUNT
            + " ORDER BY submitted_at, account_id LIMIT :limit OFFSET :offset",
        new MapSqlParameterSource().addValue("limit", size).addValue("offset", (long) page * size),
        StudentRowMappers.PROFILE_ROW);
  }

  @Override
  public long countPending() {
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM student WHERE profile_status = 'PENDING' AND " + ACTIVE_ACCOUNT,
            Map.of(),
            Long.class);
    return n == null ? 0 : n;
  }
}
