package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.student.domain.AccentFolding;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileRow;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentConstraintTranslator;

/**
 * Write adapter for {@code student} (ERD v1 §7; research B10). Every change locks or conditions on
 * the row and increments {@code version}, the review token, so a review of a stale version is
 * refused.
 */
@Repository
public class StudentProfileWriteRepositoryAdapter implements StudentProfileWriteRepository {

  /** The columns an administrator correction may write, by API field name. */
  private static final Map<String, String> CORRECTABLE =
      Map.of(
          "fullName", "full_name",
          "faculty", "faculty",
          "academicProgram", "academic_program",
          "enrollmentStatus", "enrollment_status",
          "gender", "gender");

  private final NamedParameterJdbcTemplate jdbc;

  public StudentProfileWriteRepositoryAdapter(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Reads and locks the profile until the end of the transaction. */
  @Override
  public Optional<ProfileRow> lock(UUID accountId) {
    return one(
        "SELECT "
            + StudentRowMappers.PROFILE_COLUMNS
            + " FROM student WHERE account_id = :id FOR UPDATE",
        accountId);
  }

  /** A first submission: PENDING, version 0. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-03
  @Override
  public void insertPending(UUID accountId, ProfileInput in, String fullNameSearch, Instant now) {
    try {
      jdbc.update(
          "INSERT INTO student (account_id, student_id, full_name, full_name_search, phone,"
              + " faculty, academic_program, enrollment_status, gender, profile_status,"
              + " submitted_at, created_at, created_by, updated_at, updated_by, version) VALUES"
              + " (:id, :studentId, :fullName, :search, :phone, :faculty, :program, :enrollment,"
              + " :gender, 'PENDING', :now, :now, :id, :now, :id, 0)",
          fields(accountId, in, fullNameSearch, now));
    } catch (DataIntegrityViolationException e) {
      throw StudentConstraintTranslator.translateProfileWrite(e);
    }
  }

  /** A resubmission: every field replaced, PENDING again, review cleared. */
  @Override
  public void resubmit(UUID accountId, ProfileInput in, String fullNameSearch, Instant now) {
    try {
      jdbc.update(
          "UPDATE student SET student_id = :studentId, full_name = :fullName,"
              + " full_name_search = :search, phone = :phone, faculty = :faculty,"
              + " academic_program = :program, enrollment_status = :enrollment, gender = :gender,"
              + " profile_status = 'PENDING', submitted_at = :now, reviewed_at = NULL,"
              + " reviewed_by = NULL, reviewed_by_role = NULL, rejection_reason = NULL, updated_at = :now, updated_by = :id,"
              + " version = version + 1 WHERE account_id = :id",
          fields(accountId, in, fullNameSearch, now));
    } catch (DataIntegrityViolationException e) {
      throw StudentConstraintTranslator.translateProfileWrite(e);
    }
  }

  /** After approval: the phone alone. */
  @Override
  public void updatePhone(UUID accountId, String phone, Instant now) {
    jdbc.update(
        "UPDATE student SET phone = :phone, updated_at = :now, updated_by = :id,"
            + " version = version + 1 WHERE account_id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("phone", phone)
            .addValue("now", StudentRowMappers.atUtc(now)));
  }

  /** Reads the profile and holds a share lock on it until the end of the transaction. */
  @Override
  public Optional<ProfileRow> lockShared(UUID accountId) {
    return one(
        "SELECT "
            + StudentRowMappers.PROFILE_COLUMNS
            + " FROM student WHERE account_id = :id FOR SHARE",
        accountId);
  }

  /**
   * An administrator correction of a profile already locked by the caller (US-S1-F03-002): the
   * given columns only, keyed by API field name, with the search form of the full name recomputed.
   * The Student ID, phone and profile state are never written here.
   */
  // TRACE: US-S1-F03-002 AC-S1-F03-002-03 AC-S1-F03-002-05 AC-S1-F03-002-10
  @Override
  public void correct(UUID accountId, Map<String, String> fields, UUID admin, Instant now) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("admin", admin)
            .addValue("now", StudentRowMappers.atUtc(now));
    StringBuilder set = new StringBuilder();
    fields.forEach((field, value) -> {
      String column = CORRECTABLE.get(field);
      if (column == null) {
        throw new IllegalArgumentException("Not correctable: " + field);
      }
      set.append(column).append(" = :").append(column).append(", ");
      params.addValue(column, value);
      if (column.equals("full_name")) {
        set.append("full_name_search = :full_name_search, ");
        params.addValue("full_name_search", AccentFolding.fold(value));
      }
    });
    jdbc.update(
        "UPDATE student SET "
            + set
            + "updated_at = :now, updated_by = :admin, version = version + 1"
            + " WHERE account_id = :id",
        params);
  }

  /** Records that the student opened their change history (research R8). */
  // TRACE: US-S1-F03-010 AC-S1-F03-010-02
  @Override
  public void markHistoryViewed(UUID accountId, Instant now) {
    jdbc.update(
        "UPDATE student SET history_last_viewed_at = :now WHERE account_id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("now", StudentRowMappers.atUtc(now)));
  }

  /** Records a review decision on a profile already locked by the caller. */
  @Override
  public void review(
      UUID accountId,
      ProfileStatus decision,
      UUID reviewer,
      String reviewerRole,
      String reason,
      Instant now) {
    jdbc.update(
        "UPDATE student SET profile_status = :status, reviewed_at = :now, reviewed_by = :reviewer,"
            + " reviewed_by_role = :role, rejection_reason = :reason, updated_at = :now, updated_by = :reviewer,"
            + " version = version + 1 WHERE account_id = :id",
        new MapSqlParameterSource()
            .addValue("id", accountId)
            .addValue("status", decision.name())
            .addValue("reviewer", reviewer)
            .addValue("role", reviewerRole)
            .addValue("reason", reason)
            .addValue("now", StudentRowMappers.atUtc(now)));
  }

  private Optional<ProfileRow> one(String sql, UUID accountId) {
    return jdbc.query(sql, Map.of("id", accountId), StudentRowMappers.PROFILE_ROW).stream()
        .findFirst();
  }

  private static MapSqlParameterSource fields(
      UUID accountId, ProfileInput in, String fullNameSearch, Instant now) {
    return new MapSqlParameterSource()
        .addValue("id", accountId)
        .addValue("studentId", in.studentId())
        .addValue("fullName", in.fullName())
        .addValue("search", fullNameSearch)
        .addValue("phone", in.phone())
        .addValue("faculty", in.faculty())
        .addValue("program", in.academicProgram())
        .addValue("enrollment", in.enrollmentStatus())
        .addValue("gender", in.gender())
        .addValue("now", StudentRowMappers.atUtc(now));
  }
}
