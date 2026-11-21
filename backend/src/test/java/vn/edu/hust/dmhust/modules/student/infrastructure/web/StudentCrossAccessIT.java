package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentDirectoryStatements;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T018: a student reaches only their own profile. The staff operations refuse a Student with
 * one 403 for every target, before any lookup (the directory statements are never called).
 */
class StudentCrossAccessIT extends StudentApiIT {

  @MockitoSpyBean StudentDirectoryStatements directory;

  @Test
  @Tag("AC-S1-F03-002-01")
  @Tag("AC-S1-F03-005-04")
  @Tag("BR-AUTH-04")
  void aStudentCallingTheStaffReadGetsOneForbiddenForAnyIdBeforeAnyLookup() throws Exception {
    Session a = fx.approved("cross-a");
    Session b = fx.approved("cross-b");
    clearInvocations(directory);

    List<MockHttpServletResponse> responses =
        List.of(
            get("/api/students/" + b.accountId(), a),
            get("/api/students/" + a.accountId(), a),
            get("/api/students/" + UUID.randomUUID(), a));

    for (MockHttpServletResponse response : responses) {
      assertThat(response.getStatus()).isEqualTo(403);
      assertThat(code(response)).isEqualTo("FORBIDDEN");
      assertThat(response.getContentAsString())
          .isEqualTo(responses.get(0).getContentAsString())
          .doesNotContain(b.accountId().toString());
    }
    verify(directory, never()).find(any());
  }

  @Test
  @Tag("AC-S1-F03-002-01")
  @Tag("BR-AUTH-04")
  void aStudentReadsTheirOwnProfileWithTheStudentFields() throws Exception {
    Session a = fx.approved("own-a");
    fx.approved("own-b");

    MockHttpServletResponse response = get("/api/me/student-profile", a);

    assertThat(response.getStatus()).isEqualTo(200);
    JsonNode own = data(response);
    assertThat(own.get("accountId").asText()).isEqualTo(a.accountId().toString());
    assertThat(own.get("fullName").asText()).isEqualTo("Student own-a");
    assertThat(own.get("status").asText()).isEqualTo("APPROVED");
    assertThat(own.has("email")).isTrue();
  }

  @Test
  @Tag("AC-S1-F03-003-03")
  void aStudentCallingTheSearchIsForbiddenBeforeAnyQuery() throws Exception {
    Session a = fx.approved("search-a");
    clearInvocations(directory);

    MockHttpServletResponse response = get("/api/students?name=student", a);

    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(code(response)).isEqualTo("FORBIDDEN");
    verify(directory, never()).search(any(), any());
  }
}
