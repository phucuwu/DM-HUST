package vn.edu.hust.dmhust.platform.scheduling;

import java.util.Objects;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs a job body at most once at a time across every instance sharing the database. The body runs
 * inside one transaction that first takes {@code pg_try_advisory_xact_lock} on the job's key; an
 * instance that does not get the lock skips the run. The lock ends with the transaction, so a
 * crashed instance never leaves it held.
 */
@Component
public class SingleRunJobs {

  private final TransactionTemplate transaction;
  private final JdbcOperations jdbc;

  public SingleRunJobs(PlatformTransactionManager transactions, JdbcOperations jdbc) {
    this.transaction = new TransactionTemplate(transactions);
    this.jdbc = jdbc;
  }

  /**
   * Runs {@code job} when no other run of {@code jobKey} is in progress. The body joins this
   * transaction, so its writes commit or roll back with the lock.
   *
   * @return whether the job ran
   */
  public boolean runOnce(String jobKey, Runnable job) {
    Objects.requireNonNull(jobKey, "jobKey");
    Objects.requireNonNull(job, "job");
    Boolean ran =
        transaction.execute(status -> {
          Boolean locked =
              jdbc.queryForObject(
                  "SELECT pg_try_advisory_xact_lock(hashtext(?))", Boolean.class, jobKey);
          if (!Boolean.TRUE.equals(locked)) {
            return false;
          }
          job.run();
          return true;
        });
    return Boolean.TRUE.equals(ran);
  }
}
