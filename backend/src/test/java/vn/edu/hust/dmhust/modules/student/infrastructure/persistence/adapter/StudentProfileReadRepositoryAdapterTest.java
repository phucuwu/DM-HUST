package vn.edu.hust.dmhust.modules.student.infrastructure.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.jpa.StudentJpaRepository;

class StudentProfileReadRepositoryAdapterTest {

  @Test
  @SuppressWarnings("unchecked")
  void statusOfSelectsOnlyProfileStatusWithoutLoadingStudentEntity() {
    StudentJpaRepository jpa = mock(StudentJpaRepository.class);
    NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
    UUID accountId = UUID.randomUUID();
    when(jdbc.query(anyString(), anyMap(), any(RowMapper.class)))
        .thenReturn(List.of(ProfileStatus.APPROVED));

    StudentProfileReadRepositoryAdapter adapter =
        new StudentProfileReadRepositoryAdapter(jpa, jdbc);

    assertThat(adapter.statusOf(accountId)).contains(ProfileStatus.APPROVED);
    verifyNoInteractions(jpa);
    ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<Map<String, Object>> params = ArgumentCaptor.forClass(Map.class);
    verify(jdbc).query(sql.capture(), params.capture(), any(RowMapper.class));
    assertThat(sql.getValue())
        .isEqualTo("SELECT profile_status FROM student WHERE account_id = :id");
    assertThat(params.getValue()).containsEntry("id", accountId);
  }
}
