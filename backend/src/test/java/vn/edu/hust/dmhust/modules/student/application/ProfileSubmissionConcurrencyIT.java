package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionIT.profile;
import static vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionIT.uniqueStudentId;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.modules.identity.application.auth.command.SignInHandler;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** AC-S1-F02-013-03 (BR-AUTH-142): parallel submissions cannot reserve one Student ID twice. */
@AutoConfigureMockMvc
class ProfileSubmissionConcurrencyIT extends PostgresIT {

  private static final int RUNS = 50;

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired SignInHandler signIn;
  @Autowired DmsJwtCodec codec;

  @Test
  @Tag("AC-S1-F02-013-03")
  @Tag("BR-AUTH-142")
  void twoStudentsSubmittingOneStudentIdTogetherGiveOneSuccessAndOneConflict() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < RUNS; run++) {
        String id = uniqueStudentId();
        List<Integer> statuses =
            together(pool, sessions.student("same-id-a"), sessions.student("same-id-b"), id);
        assertThat(statuses).as("run %d", run).containsExactlyInAnyOrder(200, 409);
        assertThat(
                jdbc.queryForObject(
                    "SELECT count(*) FROM student WHERE student_id = ?"
                        + " AND profile_status IN ('PENDING', 'APPROVED')",
                    Long.class,
                    id))
            .as("run %d", run)
            .isEqualTo(1);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S1-F02-013-03")
  @Tag("BR-AUTH-142")
  void oneStudentSubmittingTwiceTogetherEndsWithOneRowAtTheHigherVersion() throws Exception {
    TestSessions sessions = new TestSessions(jdbc, signIn, codec);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int run = 0; run < RUNS; run++) {
        Session student = sessions.student("twice");
        String id = uniqueStudentId();
        List<Integer> statuses = together(pool, student, student, id);
        assertThat(statuses).as("run %d", run).containsExactly(200, 200);
        assertThat(
                jdbc.queryForObject(
                    "SELECT version FROM student WHERE account_id = ?",
                    Long.class,
                    student.accountId()))
            .as("run %d", run)
            .isEqualTo(1);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  private List<Integer> together(ExecutorService pool, Session a, Session b, String id)
      throws Exception {
    CountDownLatch start = new CountDownLatch(1);
    List<Future<Integer>> results = new ArrayList<>();
    for (Session session : List.of(a, b)) {
      results.add(
          pool.submit(() -> {
            start.await();
            return submit(session, id).getStatus();
          }));
    }
    start.countDown();
    List<Integer> statuses = new ArrayList<>();
    for (Future<Integer> result : results) {
      statuses.add(result.get(30, TimeUnit.SECONDS));
    }
    return statuses;
  }

  private MockHttpServletResponse submit(Session session, String id) throws Exception {
    return mvc.perform(
            put("/api/me/student-profile")
                .with(csrf())
                .cookie(session.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(profile(id, "Parallel"))))
        .andReturn()
        .getResponse();
  }
}
