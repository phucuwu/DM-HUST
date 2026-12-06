package vn.edu.hust.dmhust.modules.student;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/**
 * S1-F03 T058: 20,000 approved students, then 20 concurrent searches, 20 concurrent profile reads
 * and 20 concurrent corrections, on the Testcontainers database. Each p95 is printed; the targets
 * are search under 500 ms, read and correction under 200 ms. A miss is reported as NOT MET with the
 * figure; no filter is weakened to pass. The bulk rows are written with SQL, because 20,000
 * sign-ups through the API would hash 20,000 passwords; the measured calls go through the API.
 * Tagged {@code performance}: run with {@code -Ddms.it.excludedGroups=
 * -Dit.test=StudentPerformanceIT}.
 */
@Tag("performance")
class StudentPerformanceIT extends StudentApiIT {

  private static final int STUDENTS = 20_000;
  private static final int CALLERS = 20;

  @Autowired PasswordHasher hasher;

  @Test
  void p95LatenciesMeetTheTargets() throws Exception {
    String run = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    UUID manager = fx.manager().accountId();
    String hash = hasher.hash("not used for sign-in");
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, password_hash,"
            + " must_change_password, created_at, updated_at, version)"
            + " SELECT gen_random_uuid(), 'perf-' || ? || '-' || g || '@example.test', 'STUDENT', ?,"
            + " false, now(), now(), 0 FROM generate_series(1, ?) g",
        run,
        hash,
        STUDENTS);
    jdbc.update(
        "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
            + " SELECT id, 'STUDENT', 'STUDENT', now() FROM user_account"
            + " WHERE login_email LIKE 'perf-' || ? || '-%'",
        run);
    jdbc.update(
        "INSERT INTO student (account_id, student_id, full_name, full_name_search, phone, faculty,"
            + " academic_program, enrollment_status, gender, profile_status, submitted_at,"
            + " reviewed_at, reviewed_by, reviewed_by_role, created_at, created_by, updated_at,"
            + " updated_by, version)"
            + " SELECT id, 'P' || ? || lpad(split_part(split_part(login_email, '-', 3), '@', 1), 6, '0'),"
            + " 'Nguyễn Văn Perf ' || split_part(split_part(login_email, '-', 3), '@', 1),"
            + " 'nguyen van perf ' || split_part(split_part(login_email, '-', 3), '@', 1),"
            + " '09' || lpad(split_part(split_part(login_email, '-', 3), '@', 1), 8, '0'),"
            + " 'Faculty ' || (random() * 20)::int, 'Program', 'STUDYING', 'MALE', 'APPROVED',"
            + " now(), now(), ?, 'HOUSING_MANAGER', now(), id, now(), id, 0"
            + " FROM user_account WHERE login_email LIKE 'perf-' || ? || '-%'",
        run, manager, run);
    jdbc.execute("ANALYZE student");
    List<UUID> ids =
        jdbc.queryForList(
            "SELECT account_id FROM student WHERE student_id LIKE 'P' || ? || '%' LIMIT ?",
            UUID.class, run, CALLERS);
    Session reader = fx.manager();
    Session admin = fx.administrator();
    get("/api/students?name=perf 12", reader);

    long search =
        p95(
            ids.stream()
                .<Callable<Void>>map(id ->
                    () -> {
                      MockHttpServletResponse response =
                          get("/api/students?name=nguyen van perf 1&faculty=Faculty 3", reader);
                      assertThat(response.getStatus()).isEqualTo(200);
                      return null;
                    })
                .toList());
    long read =
        p95(
            ids.stream()
                .<Callable<Void>>map(id ->
                    () -> {
                      assertThat(get("/api/students/" + id, reader).getStatus()).isEqualTo(200);
                      return null;
                    })
                .toList());
    long correct =
        p95(
            ids.stream()
                .<Callable<Void>>map(id ->
                    () -> {
                      Map<String, Object> body = new LinkedHashMap<>();
                      body.put("version", 0);
                      body.put("faculty", "Corrected");
                      MockHttpServletResponse response = patch("/api/students/" + id, admin, body);
                      assertThat(response.getStatus()).isEqualTo(200);
                      return null;
                    })
                .toList());
    System.out.printf(
        "S1-F03 p95 (ms) over %d students: search %d (target 500), read %d (target 200),"
            + " correction %d (target 200)%n",
        STUDENTS, search, read, correct);
    assertThat(search).as("search p95 ms").isLessThan(500);
    assertThat(read).as("read p95 ms").isLessThan(200);
    assertThat(correct).as("correction p95 ms").isLessThan(200);
  }

  /** Runs every task at once from a latch and returns the p95 of their durations in ms. */
  private static long p95(List<Callable<Void>> tasks) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<Long>> futures = new ArrayList<>();
      for (Callable<Void> task : tasks) {
        futures.add(
            pool.submit(() -> {
              start.await();
              long begin = System.nanoTime();
              task.call();
              return (System.nanoTime() - begin) / 1_000_000;
            }));
      }
      start.countDown();
      List<Long> durations = new ArrayList<>();
      for (Future<Long> future : futures) {
        durations.add(future.get(60, TimeUnit.SECONDS));
      }
      Collections.sort(durations);
      return durations.get((int) Math.ceil(durations.size() * 0.95) - 1);
    } finally {
      pool.shutdownNow();
    }
  }
}
