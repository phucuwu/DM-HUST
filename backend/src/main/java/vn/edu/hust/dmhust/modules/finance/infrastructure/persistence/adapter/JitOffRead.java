package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.util.function.Supplier;
import javax.sql.DataSource;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.support.JdbcAccessor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Decision JIT-1 (S2-F15, record 29): a {@link PostedBalanceSql} statement runs with PostgreSQL JIT
 * compilation off. JIT compiling the one-statement report read cost 1.1-6.4 s per execution in the
 * 15k benchmark (benchmark-15k-procedure-and-results-20261229.md, B-1).
 *
 * <p>The setting is {@code SET LOCAL}, so PostgreSQL drops it when the transaction ends and it
 * never reaches the next borrower of the pooled connection. Inside a caller's transaction the
 * statement joins it and the setting lasts until that transaction ends; without one, a read-only
 * transaction is opened around just the SET and the statement. The read is still one SQL statement,
 * so it still reads one snapshot and one cut, takes no lock and keeps its text unchanged.
 */
final class JitOffRead {
  static final String SET_LOCAL_JIT_OFF = "SET LOCAL jit = off";

  private JitOffRead() {}

  // TRACE: US-S2-F15-008 AC-S2-F15-008-05
  static <T> T query(
      NamedParameterJdbcOperations jdbc,
      String sql,
      SqlParameterSource params,
      ResultSetExtractor<T> extractor) {
    Supplier<T> read =
        () -> {
          jdbc.getJdbcOperations().execute(SET_LOCAL_JIT_OFF);
          return jdbc.query(sql, params, extractor);
        };
    if (TransactionSynchronizationManager.isActualTransactionActive()) return read.get();
    var transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource(jdbc)));
    transaction.setReadOnly(true);
    return transaction.execute(status -> read.get());
  }

  private static DataSource dataSource(NamedParameterJdbcOperations jdbc) {
    if (jdbc.getJdbcOperations() instanceof JdbcAccessor accessor
        && accessor.getDataSource() != null) return accessor.getDataSource();
    throw new IllegalStateException("Posted-balance read needs a DataSource-backed JdbcTemplate");
  }
}
