package vn.edu.hust.dmhust.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Decision L-12 rests on Spring turning PostgreSQL's lock timeout, deadlock and serialization
 * failures into {@link PessimisticLockingFailureException}. Since Spring 6 a {@link JdbcTemplate}
 * does so only when {@code sql-error-codes.xml} is at the classpath root; without it a lock timeout
 * (SQLState 55P03) arrives as an uncategorized exception, which neither {@code ContentionRetry} nor
 * the 409 {@code CONCURRENT_RETRY} handler recognizes.
 */
class SqlErrorTranslationTest {

  @Test
  void postgresContentionStatesBecomePessimisticLockingFailures() throws Exception {
    JdbcTemplate jdbc = new JdbcTemplate(postgres());
    for (String state : new String[] {"55P03", "40P01", "40001"}) {
      assertThat(translate(jdbc, state))
          .as(state)
          .isInstanceOf(PessimisticLockingFailureException.class);
    }
  }

  @Test
  void constraintStatesStayDataIntegrityViolations() throws Exception {
    JdbcTemplate jdbc = new JdbcTemplate(postgres());
    assertThat(translate(jdbc, "23505")).isInstanceOf(DuplicateKeyException.class);
    for (String state : new String[] {"23502", "23503", "23514"}) {
      assertThat(translate(jdbc, state))
          .as(state)
          .isInstanceOf(DataIntegrityViolationException.class);
    }
  }

  private static DataAccessException translate(JdbcTemplate jdbc, String state) {
    return jdbc.getExceptionTranslator()
        .translate("test", "SELECT 1", new SQLException("synthetic", state));
  }

  private static DataSource postgres() throws SQLException {
    DatabaseMetaData metaData = mock(DatabaseMetaData.class);
    when(metaData.getDatabaseProductName()).thenReturn("PostgreSQL");
    Connection connection = mock(Connection.class);
    when(connection.getMetaData()).thenReturn(metaData);
    DataSource dataSource = mock(DataSource.class);
    when(dataSource.getConnection()).thenReturn(connection);
    return dataSource;
  }
}
