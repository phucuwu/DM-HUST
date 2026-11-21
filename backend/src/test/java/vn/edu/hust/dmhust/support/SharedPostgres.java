package vn.edu.hust.dmhust.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.testcontainers.containers.PostgreSQLContainer;

/** One PostgreSQL 17 container for the whole test run, plus fresh empty databases on demand. */
public final class SharedPostgres {

  public static final PostgreSQLContainer<?> CONTAINER =
      new PostgreSQLContainer<>("postgres:17").withDatabaseName("dms").withUsername("dms");

  static {
    CONTAINER.start();
  }

  private SharedPostgres() {}

  /** Creates a new, empty database in the shared container and returns its JDBC URL. */
  public static String freshDatabase() {
    String name = "db_" + UUID.randomUUID().toString().replace("-", "");
    try (Connection c = adminConnection();
        Statement s = c.createStatement()) {
      s.execute("CREATE DATABASE " + name);
    } catch (SQLException e) {
      throw new IllegalStateException("Could not create test database", e);
    }
    return CONTAINER.getJdbcUrl().replace("/" + CONTAINER.getDatabaseName(), "/" + name);
  }

  public static Connection connect(String jdbcUrl) throws SQLException {
    return DriverManager.getConnection(jdbcUrl, CONTAINER.getUsername(), CONTAINER.getPassword());
  }

  private static Connection adminConnection() throws SQLException {
    return connect(CONTAINER.getJdbcUrl());
  }
}
