package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.application.port.read.HomeProfileRow;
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
    return jdbc
        .query(
            "SELECT profile_status FROM student WHERE account_id = :id",
            Map.of("id", accountId),
            (rs, i) -> ProfileStatus.valueOf(rs.getString("profile_status")))
        .stream()
        .findFirst();
  }

  // TRACE: US-S1-F03-006 AC-S1-F03-006-01 US-S1-F03-010 AC-S1-F03-010-01
  @Override
  public Optional<HomeProfileRow> findHomeProfile(UUID accountId) {
    return jpa.findHomeProfileByAccountId(accountId);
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

  // TRACE: US-S2-F12-009 AC-S2-F12-009-02
  @Override
  public List<ProfileRow> findAll(Collection<UUID> accountIds) {
    if (accountIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT " + StudentRowMappers.PROFILE_COLUMNS + " FROM student WHERE account_id IN (:ids)",
        Map.of("ids", accountIds),
        StudentRowMappers.PROFILE_ROW);
  }

  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  public Optional<ProfileRow> findForShare(UUID accountId) {
    return jdbc
        .query(
            "SELECT "
                + StudentRowMappers.PROFILE_COLUMNS
                + " FROM student WHERE account_id = :id FOR SHARE",
            Map.of("id", accountId),
            StudentRowMappers.PROFILE_ROW)
        .stream()
        .findFirst();
  }

  /**
   * PostgreSQL sorts before it applies the locking clause, so the rows are locked in {@code uuid}
   * order (constitution §V: one tier at a time, in ascending key order).
   */
  // TRACE: US-S2-F12-009 AC-S2-F12-009-03
  @Override
  public List<ProfileRow> findAllForShare(Collection<UUID> accountIds) {
    if (accountIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        "SELECT "
            + StudentRowMappers.PROFILE_COLUMNS
            + " FROM student WHERE account_id IN (:ids) ORDER BY account_id FOR SHARE",
        Map.of("ids", accountIds),
        StudentRowMappers.PROFILE_ROW);
  }
}
