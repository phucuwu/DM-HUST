package vn.edu.hust.dmhust.modules.application.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Starts actions on separate threads at the same moment and collects their results. */
public final class Race {

  private Race() {}

  public static <T> List<T> run(List<Callable<T>> actions) throws Exception {
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(actions.size());
    try {
      List<Future<T>> calls = new ArrayList<>();
      for (Callable<T> action : actions) {
        calls.add(
            pool.submit(() -> {
              start.await();
              return action.call();
            }));
      }
      start.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> call : calls) {
        results.add(call.get(30, TimeUnit.SECONDS));
      }
      return results;
    } finally {
      pool.shutdownNow();
    }
  }
}
