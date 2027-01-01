package vn.edu.hust.dmhust.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.testcontainers.containers.PostgreSQLContainer;

/** One PostgreSQL 17 container for the whole test run, plus fresh and cloned databases. */
public final class SharedPostgres {

  /** Populates a newly created template database before it is sealed for cloning. */
  @FunctionalInterface
  public interface DatabaseInitializer {
    void initialize(String jdbcUrl) throws Exception;
  }

  /**
   * Every cached Spring test context keeps its own connection pool open, so the default limit of
   * 100 connections runs out as test contexts multiply; fsync stays off as Testcontainers' default.
   */
  public static final PostgreSQLContainer<?> CONTAINER =
      new PostgreSQLContainer<>("postgres:17")
          .withDatabaseName("dms")
          .withUsername("dms")
          .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=300");

  private static final Map<String, String> TEMPLATES = new HashMap<>();

  static {
    CONTAINER.start();
  }

  private SharedPostgres() {}

  /** Creates a new, empty database in the shared container and returns its JDBC URL. */
  public static String freshDatabase() {
    String name = "db_" + UUID.randomUUID().toString().replace("-", "");
    createDatabase(name, null);
    return jdbcUrl(name);
  }

  /**
   * Returns a fresh isolated database cloned from a template migrated with {@code changelog}. Each
   * changelog is migrated once per JVM instead of once per test database.
   */
  public static String migratedDatabase(String changelog) {
    return templateDatabase(
        "liquibase:" + changelog,
        url -> {
          try (Connection c = connect(url);
              var resources = new ClassLoaderResourceAccessor();
              var liquibase = new Liquibase(changelog, resources, new JdbcConnection(c))) {
            liquibase.update(new Contexts(), new LabelExpression());
          }
        });
  }

  /**
   * Returns a fresh isolated database cloned from a lazily initialized template keyed by {@code
   * key}. The template is sealed after initialization so no test can mutate it.
   */
  public static String templateDatabase(String key, DatabaseInitializer initializer) {
    synchronized (TEMPLATES) {
      String template = TEMPLATES.get(key);
      if (template == null) {
        template = "tpl_" + shortHash(key);
        createDatabase(template, null);
        try {
          initializer.initialize(jdbcUrl(template));
        } catch (Exception e) {
          dropDatabaseQuietly(template);
          throw new IllegalStateException("Could not initialize template database for " + key, e);
        }
        sealTemplate(template);
        TEMPLATES.put(key, template);
      }
      String clone = "db_" + UUID.randomUUID().toString().replace("-", "");
      createDatabase(clone, template);
      return jdbcUrl(clone);
    }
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

  private static String jdbcUrl(String databaseName) {
    return CONTAINER.getJdbcUrl().replace("/" + CONTAINER.getDatabaseName(), "/" + databaseName);
  }

  private static void createDatabase(String name, String template) {
    String sql =
        template == null
            ? "CREATE DATABASE " + name
            : "CREATE DATABASE " + name + " TEMPLATE " + template;
    try (Connection c = adminConnection();
        Statement s = c.createStatement()) {
      s.execute(sql);
    } catch (SQLException e) {
      throw new IllegalStateException("Could not create test database " + name, e);
    }
  }

  private static void sealTemplate(String template) {
    try (Connection c = adminConnection();
        Statement s = c.createStatement()) {
      s.execute("ALTER DATABASE " + template + " WITH ALLOW_CONNECTIONS false");
      try (PreparedStatement terminate =
          c.prepareStatement(
              "SELECT pg_terminate_backend(pid) FROM pg_stat_activity"
                  + " WHERE datname = ? AND pid <> pg_backend_pid()")) {
        terminate.setString(1, template);
        terminate.execute();
      }
      waitForNoConnections(c, template);
      s.execute("ALTER DATABASE " + template + " WITH IS_TEMPLATE true");
    } catch (SQLException e) {
      dropDatabaseQuietly(template);
      throw new IllegalStateException("Could not seal template database " + template, e);
    }
  }

  private static void waitForNoConnections(Connection c, String database) throws SQLException {
    long deadline = System.nanoTime() + 5_000_000_000L;
    try (PreparedStatement count =
        c.prepareStatement(
            "SELECT count(*) FROM pg_stat_activity"
                + " WHERE datname = ? AND pid <> pg_backend_pid()")) {
      count.setString(1, database);
      while (true) {
        try (ResultSet rs = count.executeQuery()) {
          rs.next();
          if (rs.getInt(1) == 0) {
            return;
          }
        }
        if (System.nanoTime() >= deadline) {
          throw new SQLException("Timed out waiting for connections to close on " + database);
        }
        try {
          Thread.sleep(10);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new SQLException("Interrupted waiting to seal template " + database, e);
        }
      }
    }
  }

  private static void dropDatabaseQuietly(String name) {
    try (Connection c = adminConnection();
        Statement s = c.createStatement()) {
      s.execute("DROP DATABASE IF EXISTS " + name + " WITH (FORCE)");
    } catch (SQLException ignored) {
      // Best-effort cleanup of a failed template.
    }
  }

  private static String shortHash(String key) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest, 0, 12);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }

  private static Connection adminConnection() throws SQLException {
    return connect(CONTAINER.getJdbcUrl());
  }
}
