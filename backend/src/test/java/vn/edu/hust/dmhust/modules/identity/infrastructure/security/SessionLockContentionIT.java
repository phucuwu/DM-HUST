package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * Decision L-12 on the authentication path: a request whose session row another transaction holds
 * past the lock timeout answers 409 {@code CONCURRENT_RETRY} from {@link
 * SessionAuthenticationFilter}, not a server error. This test holds a real {@code dms_session} row
 * lock longer than {@code lock_timeout} on purpose, so it takes about five seconds.
 */
@AutoConfigureMockMvc
class SessionLockContentionIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired PlatformTransactionManager transactions;

  @Test
  void aSessionRowHeldPastTheLockTimeoutAnswers409ConcurrentRetry() throws Exception {
    Session session =
        new TestSessions(jdbc, signIn, codec).staff("session-lock", RoleCode.FINANCE_STAFF);
    ExecutorService pool = Executors.newSingleThreadExecutor();
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<?> holder =
          pool.submit(() ->
              new TransactionTemplate(transactions)
                  .executeWithoutResult(status -> {
                    jdbc.queryForList(
                        "SELECT id FROM dms_session WHERE id = ? FOR UPDATE", session.sessionId());
                    locked.countDown();
                    await(release);
                  }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

      MockHttpServletResponse contended =
          mvc.perform(get("/api/me").cookie(session.cookie())).andReturn().getResponse();

      assertThat(contended.getStatus()).as(contended.getContentAsString()).isEqualTo(409);
      assertThat(contended.getContentAsString()).contains("\"code\":\"CONCURRENT_RETRY\"");
      release.countDown();
      holder.get(10, TimeUnit.SECONDS);
      assertThat(
              mvc.perform(get("/api/me").cookie(session.cookie()))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .isEqualTo(200);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  private static void await(CountDownLatch latch) {
    try {
      // Longer than lock_timeout (5 s): the request above must give up first.
      latch.await(15, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
