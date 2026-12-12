package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionIT.profile;
import static vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionIT.uniqueStudentId;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * AC-S1-F02-013-09 (research B10): an approval of a version the student has since edited is
 * refused; an approval racing an edit always ends in the state of one serial order.
 */
@AutoConfigureMockMvc
class ProfileReviewConcurrencyIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  @Test
  @Tag("AC-S1-F02-013-09")
  @Tag("AC-S2-F12-009-01")
  void approvingAStaleVersionIsRefusedAndTheProfileStaysPending() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    Session manager = sessions.staff("stale-reviewer", RoleCode.ACCOMMODATION_STAFF);
    Session student = sessions.student("stale-student");
    String id = uniqueStudentId();
    long seen = version(perform(submit(student, id, "Seen by the reviewer")));
    perform(submit(student, id, "Edited afterwards"));

    MockHttpServletResponse stale = perform(approve(manager, student, seen));

    assertThat(stale.getStatus()).isEqualTo(409);
    assertThat(stale.getContentAsString()).contains("\"code\":\"PROFILE_VERSION_CONFLICT\"");
    assertThat(statusOf(student)).isEqualTo("PENDING");
  }

  @Test
  @Tag("AC-S1-F02-013-09")
  @Tag("AC-S2-F12-009-01")
  void anApprovalRacingAnEditEndsAsOneSerialOrder() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    Session manager = sessions.staff("race-reviewer", RoleCode.ACCOMMODATION_STAFF);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < 50; run++) {
        Session student = sessions.student("race-student");
        String id = uniqueStudentId();
        long version = version(perform(submit(student, id, "Original")));

        CountDownLatch start = new CountDownLatch(1);
        Future<Integer> approval =
            pool.submit(() -> {
              start.await();
              return perform(approve(manager, student, version)).getStatus();
            });
        Future<Integer> edit =
            pool.submit(() -> {
              start.await();
              return perform(submit(student, id, "Edited")).getStatus();
            });
        start.countDown();
        int approved = approval.get(30, TimeUnit.SECONDS);
        int edited = edit.get(30, TimeUnit.SECONDS);

        Map<String, Object> row =
            jdbc.queryForMap(
                "SELECT profile_status, full_name FROM student WHERE account_id = ?",
                student.accountId());
        if (approved == 200) {
          // approve, then edit: the edit of an approved name is refused
          assertThat(edited).as("run %d", run).isEqualTo(403);
          assertThat(row.get("profile_status")).isEqualTo("APPROVED");
          assertThat(row.get("full_name")).isEqualTo("Original");
        } else {
          // edit, then approve: the approval saw a stale version
          assertThat(approved).as("run %d", run).isEqualTo(409);
          assertThat(edited).isEqualTo(200);
          assertThat(row.get("profile_status")).isEqualTo("PENDING");
          assertThat(row.get("full_name")).isEqualTo("Edited");
        }
      }
    } finally {
      pool.shutdownNow();
    }
  }

  private MockHttpServletRequestBuilder submit(Session student, String id, String name)
      throws Exception {
    return put("/api/me/student-profile")
        .with(csrf())
        .cookie(student.cookie())
        .contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(profile(id, name)));
  }

  private MockHttpServletRequestBuilder approve(Session manager, Session student, long version)
      throws Exception {
    return post("/api/student-profiles/" + student.accountId() + "/approve")
        .with(csrf())
        .cookie(manager.cookie())
        .contentType(MediaType.APPLICATION_JSON)
        .content(json.writeValueAsString(Map.of("version", version)));
  }

  private MockHttpServletResponse perform(MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request).andReturn().getResponse();
  }

  private long version(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).isEqualTo(200);
    return json.readTree(response.getContentAsString()).get("data").get("version").asLong();
  }

  private String statusOf(Session student) {
    return jdbc.queryForObject(
        "SELECT profile_status FROM student WHERE account_id = ?",
        String.class,
        student.accountId());
  }
}
