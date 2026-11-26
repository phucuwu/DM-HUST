package vn.edu.hust.dmhust.modules.student.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.ProfileAlreadyExistsException;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter.CorrectionRequestWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter.StudentProfileWriteRepositoryAdapter;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ErrorKind;

class StudentConstraintTranslatorTest {

  private static DataIntegrityViolationException violation(String constraint) {
    return new DataIntegrityViolationException(
        "could not execute statement",
        new SQLException(
            "ERROR: duplicate key value violates unique constraint \"" + constraint + "\""));
  }

  @Test
  void studentIdConstraintBecomesConflictWithoutSqlInMessage() {
    RuntimeException translated =
        StudentConstraintTranslator.translateProfileWrite(
            violation(StudentConstraintTranslator.STUDENT_ID_INDEX));

    assertThat(translated)
        .isInstanceOfSatisfying(
            DomainException.class,
            conflict -> {
              assertThat(conflict.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(conflict.code()).isEqualTo("STUDENT_ID_TAKEN");
              assertThat(conflict.getMessage()).doesNotContain("duplicate key", "ux_", "ERROR");
            });
  }

  @Test
  void primaryKeyConstraintBecomesProfileAlreadyExistsException() {
    RuntimeException translated =
        StudentConstraintTranslator.translateProfileWrite(
            violation(StudentConstraintTranslator.PRIMARY_KEY));

    assertThat(translated).isInstanceOf(ProfileAlreadyExistsException.class);
  }

  @Test
  void openCorrectionConstraintBecomesConflictWithoutSqlInMessage() {
    RuntimeException translated =
        StudentConstraintTranslator.translateCorrectionWrite(
            violation(StudentConstraintTranslator.OPEN_INDEX));

    assertThat(translated)
        .isInstanceOfSatisfying(
            DomainException.class,
            conflict -> {
              assertThat(conflict.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(conflict.code()).isEqualTo("CORRECTION_REQUEST_ALREADY_OPEN");
              assertThat(conflict.getMessage()).doesNotContain("duplicate key", "ux_", "ERROR");
            });
  }

  @Test
  void unknownConstraintsAreReturnedUnchanged() {
    DataIntegrityViolationException other = violation("ck_student_unknown");
    assertThat(StudentConstraintTranslator.translateProfileWrite(other)).isSameAs(other);
    assertThat(StudentConstraintTranslator.translateCorrectionWrite(other)).isSameAs(other);

    DataIntegrityViolationException noCause = new DataIntegrityViolationException("x");
    assertThat(StudentConstraintTranslator.translateProfileWrite(noCause)).isSameAs(noCause);
    assertThat(StudentConstraintTranslator.translateCorrectionWrite(noCause)).isSameAs(noCause);
  }

  @Test
  void studentProfileWriteAdapterTranslatesInsertAndResubmitConstraintViolations() {
    NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    StudentProfileWriteRepositoryAdapter adapter = new StudentProfileWriteRepositoryAdapter(jdbc);
    ProfileInput input = new ProfileInput("20260001", "Nguyen Van A", null, null, null, null, null);
    Instant now = Instant.parse("2026-11-25T10:00:00Z");

    when(jdbc.update(anyString(), any(SqlParameterSource.class)))
        .thenThrow(violation(StudentConstraintTranslator.PRIMARY_KEY))
        .thenThrow(violation(StudentConstraintTranslator.STUDENT_ID_INDEX));

    assertThatThrownBy(() -> adapter.insertPending(UUID.randomUUID(), input, "nguyen van a", now))
        .isInstanceOf(ProfileAlreadyExistsException.class);

    assertThatThrownBy(() -> adapter.resubmit(UUID.randomUUID(), input, "nguyen van a", now))
        .isInstanceOfSatisfying(
            DomainException.class,
            conflict -> {
              assertThat(conflict.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(conflict.code()).isEqualTo("STUDENT_ID_TAKEN");
            });
  }

  @Test
  void correctionRequestWriteAdapterTranslatesOpenIndexViolation() {
    NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    CorrectionRequestWriteRepositoryAdapter adapter =
        new CorrectionRequestWriteRepositoryAdapter(jdbc, new ObjectMapper());
    Instant now = Instant.parse("2026-11-25T10:00:00Z");

    when(jdbc.update(anyString(), any(SqlParameterSource.class)))
        .thenThrow(violation(StudentConstraintTranslator.OPEN_INDEX));

    assertThatThrownBy(() ->
            adapter.insertOpen(
                UUID.randomUUID(), UUID.randomUUID(), Map.of("faculty", "IT"), "typo", now))
        .isInstanceOfSatisfying(
            DomainException.class,
            conflict -> {
              assertThat(conflict.kind()).isEqualTo(ErrorKind.CONFLICT);
              assertThat(conflict.code()).isEqualTo("CORRECTION_REQUEST_ALREADY_OPEN");
            });
  }
}
