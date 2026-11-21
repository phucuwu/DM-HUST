package vn.edu.hust.dmhust.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.testcontainers.containers.PostgreSQLContainer;

/** One PostgreSQL 17 container for the whole test run, plus fresh empty databases on demand. */
public final class SharedPostgres {

  /**
   * Every cached Spring test context keeps its own connection pool open, so the default limit of
   * 100 connections runs out as test contexts multiply; fsync stays off as Testcontainers' default.
   */
  public static final PostgreSQLContainer<?> CONTAINER =
      new PostgreSQLContainer<>("postgres:17")
          .withDatabaseName("dms")
          .withUsername("dms")
          .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=300");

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

  /** The database name in a JDBC URL, without any query parameters. */
  public static String databaseName(String jdbcUrl) {
    String path = jdbcUrl.substring(jdbcUrl.lastIndexOf('/') + 1);
    int query = path.indexOf('?');
    return query < 0 ? path : path.substring(0, query);
  }

  public static Connection connect(String jdbcUrl) throws SQLException {
    return DriverManager.getConnection(jdbcUrl, CONTAINER.getUsername(), CONTAINER.getPassword());
  }

  private static Connection adminConnection() throws SQLException {
    return connect(CONTAINER.getJdbcUrl());
  }
}
