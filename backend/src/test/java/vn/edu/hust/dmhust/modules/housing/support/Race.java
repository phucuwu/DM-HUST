package vn.edu.hust.dmhust.modules.housing.support;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Two operations started together behind a latch, each on its own thread as the Housing Manager
 * (research R4: concurrency proven by real races, never by mocks). A refusal of either side is an
 * expected outcome; only the database state afterwards is asserted.
 */
public final class Race {

  private Race() {}

  /** Runs {@code a} and {@code b} at the same time and waits for both. */
  public static void run(Runnable a, Runnable b) {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch go = new CountDownLatch(1);
    try {
      List<Future<?>> futures =
          List.of(pool.submit(() -> side(a, ready, go)), pool.submit(() -> side(b, ready, go)));
      ready.await(10, TimeUnit.SECONDS);
      go.countDown();
      for (Future<?> f : futures) {
        f.get(30, TimeUnit.SECONDS);
      }
    } catch (Exception e) {
      throw new IllegalStateException("race did not finish", e);
    } finally {
      pool.shutdownNow();
    }
  }

  private static void side(Runnable operation, CountDownLatch ready, CountDownLatch go) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                HousingPrincipals.HOUSING_MANAGER.accountId().toString(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_HOUSING_MANAGER"))));
    try {
      ready.countDown();
      go.await();
      operation.run();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (RuntimeException refused) {
      // A refusal is one of the two legal outcomes; the state check decides.
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
