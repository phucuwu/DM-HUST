package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.modules.student.application.port.read.StudentReadRepository;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * Regression check for student directory paging snapshot isolation: page rows and total count in
 * {@code ReadStudentHandler#search} must observe one PostgreSQL snapshot even when another
 * transaction commits a matching change between the two queries.
 */
class StudentSearchSnapshotIT extends StudentApiIT {

  @MockitoSpyBean StudentReadRepository directory;

  @Test
  @Tag("AC-S1-F03-003-01")
  @Tag("AC-S1-F03-003-07")
  void pageRowsAndTotalObserveOnePostgreSqlSnapshotAcrossConcurrentCommit() throws Exception {
    String prefix =
        "Q" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    seedStudent(prefix + "01", "Snapshot One", true);
    seedStudent(prefix + "02", "Snapshot Two", true);
    Session pending = seedStudent(prefix + "03", "Snapshot Three", false);
    UUID reviewerId = fx.reviewer().accountId();
    Session reader = fx.staff(RoleCode.ACCOMMODATION_STAFF);

    AtomicBoolean committedBetweenQueries = new AtomicBoolean(false);
    ExecutorService writer = Executors.newSingleThreadExecutor();
    doAnswer(
            invocation -> {
              if (committedBetweenQueries.compareAndSet(false, true)) {
                writer
                    .submit(() ->
                        jdbc.update(
                            "UPDATE student SET profile_status = 'APPROVED', reviewed_at ="
                                + " now(), reviewed_by = ?, reviewed_by_role = 'ACCOMMODATION_STAFF' WHERE account_id = ?",
                            reviewerId,
                            pending.accountId()))
                    .get(10, TimeUnit.SECONDS);
              }
              return invocation.callRealMethod();
            })
        .when(directory)
        .count(any(), any());

    try {
      MockHttpServletResponse response =
          get("/api/students?studentId=" + prefix + "&size=2&page=0", reader);
      assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
      assertThat(committedBetweenQueries).isTrue();

      JsonNode page = data(response);
      assertThat(page.get("items")).hasSize(2);
      assertThat(page.get("totalElements").asLong()).isEqualTo(2L);
      assertThat(page.get("totalPages").asInt()).isEqualTo(1);

      MockHttpServletResponse nextResponse =
          get("/api/students?studentId=" + prefix + "&size=10&page=0", reader);
      assertThat(nextResponse.getStatus()).as(nextResponse.getContentAsString()).isEqualTo(200);
      JsonNode nextPage = data(nextResponse);
      assertThat(nextPage.get("items")).hasSize(3);
      assertThat(nextPage.get("totalElements").asLong()).isEqualTo(3L);
    } finally {
      writer.shutdownNow();
    }
  }

  private Session seedStudent(String studentId, String fullName, boolean approve) throws Exception {
    Map<String, Object> profile = StudentFixtures.profile(fullName);
    profile.put("studentId", studentId);
    return approve ? fx.approved("snap", profile) : fx.pending("snap", profile);
  }
}
