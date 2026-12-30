package vn.edu.hust.dmhust.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.Scope;
import liquibase.SingletonScopeManager;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** US-S1-F01-007: the schema is created only by versioned, append-only migrations. */
class MigrationIT {

  private static final String FIXTURE_CHANGESET = "test-fixture-001-fixture-item";

  @Test
  @Tag("AC-S1-F01-007-01")
  @Tag("AC-S3-F23-002-01")
  void emptyDatabaseGetsEveryChangesetOnceInOrderAndReportsReady() throws Exception {
    String db = SharedPostgres.freshDatabase();
    try (ConfigurableApplicationContext app = AppRunner.start(db, "test")) {
      assertThat(app.getBean(HealthEndpoint.class).healthForPath("readiness").getStatus())
          .isEqualTo(Status.UP);
    }
    List<String> ids = query(db, "SELECT id FROM databasechangelog ORDER BY orderexecuted");
    assertThat(ids).contains(FIXTURE_CHANGESET).doesNotHaveDuplicates();
    assertThat(tableExists(db, "fixture_item")).isTrue();
    // Module folders in the master's order, Finance included since record 22 C-3.
    List<String> modules = new ArrayList<>();
    for (String filename :
        query(db, "SELECT filename FROM databasechangelog ORDER BY orderexecuted")) {
      if (!filename.matches("db/changelog/[a-z]+/[^/]+\\.xml")) continue;
      String module = filename.split("/")[2];
      if (modules.isEmpty() || !modules.getLast().equals(module)) modules.add(module);
    }
    assertThat(modules)
        .containsExactly(
            "platform",
            "identity",
            "student",
            "housing",
            "application",
            "accommodation",
            "finance",
            "notification");
  }

  @Test
  @Tag("AC-S1-F01-007-02")
  @Tag("AC-S3-F23-002-01")
  @Tag("AC-S3-F23-002-02")
  void restartAppliesNothing() throws Exception {
    String db = SharedPostgres.freshDatabase();
    try (ConfigurableApplicationContext app = AppRunner.start(db, "test")) {
      assertThat(app.isActive()).isTrue();
    }
    List<String> before = query(db, "SELECT id || '|' || dateexecuted FROM databasechangelog");
    try (ConfigurableApplicationContext app = AppRunner.start(db, "test")) {
      assertThat(app.isActive()).isTrue();
    }
    assertThat(query(db, "SELECT id || '|' || dateexecuted FROM databasechangelog"))
        .containsExactlyInAnyOrderElementsOf(before);
  }

  @Test
  @Tag("AC-S1-F01-007-03")
  void editingAnAppliedChangesetIsDetectedAndChangesNothing(@TempDir Path dir) throws Exception {
    String db = SharedPostgres.freshDatabase();
    try (ConfigurableApplicationContext app = AppRunner.start(db, "test")) {
      assertThat(app.isActive()).isTrue();
    }
    String filename =
        query(db, "SELECT filename FROM databasechangelog WHERE id = '" + FIXTURE_CHANGESET + "'")
            .get(0);
    Path tampered = dir.resolve("tampered.xml");
    Files.writeString(
        tampered,
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <databaseChangeLog xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
            xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog https://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-latest.xsd"
            logicalFilePath="%s">
          <changeSet id="%s" author="dms-tests">
            <createTable tableName="fixture_item">
              <column name="id" type="uuid"><constraints primaryKey="true" nullable="false"/></column>
              <column name="name" type="varchar(201)"><constraints nullable="false"/></column>
              <column name="version" type="bigint"><constraints nullable="false"/></column>
            </createTable>
          </changeSet>
        </databaseChangeLog>
        """
            .formatted(filename, FIXTURE_CHANGESET));

    assertThatThrownBy(() ->
            AppRunner.start(
                db, "test", "spring.liquibase.change-log=file:" + tampered.toAbsolutePath()))
        .hasStackTraceContaining("ValidationFailedException")
        .hasStackTraceContaining("check")
        .hasStackTraceContaining(FIXTURE_CHANGESET);
    assertThat(
            query(
                db,
                "SELECT character_maximum_length::text FROM information_schema.columns"
                    + " WHERE table_name = 'fixture_item' AND column_name = 'name'"))
        .containsExactly("200");
  }

  /**
   * Spec edge case: two instances starting together on an empty database. Observed behavior: both
   * try to create Liquibase's lock table, so one of them may fail with a duplicate-key error. What
   * the spec requires still holds: no changeset is applied twice, and the failed instance starts
   * normally when it is retried.
   *
   * <p>Each instance runs on its own new thread with its own Liquibase scope manager, as two
   * separate processes would. By default Liquibase keeps one scope stack per JVM, inherited by
   * every thread; two in-process starts then interleave their scopes ("Cannot end scope ... when
   * currently at scope ..."), and the corrupted stack makes every later Liquibase run in the JVM
   * report a circular {@code includeAll}. Seen on CI only, where the timing exposed it.
   */
  @Test
  @Tag("AC-S1-F01-007-01")
  void twoInstancesStartingTogetherNeverApplyAChangesetTwice() throws Exception {
    String db = SharedPostgres.freshDatabase();
    ExecutorService instances = Executors.newFixedThreadPool(2);
    CompletableFuture<ConfigurableApplicationContext> a =
        CompletableFuture.supplyAsync(() -> startAsSeparateInstance(db), instances);
    CompletableFuture<ConfigurableApplicationContext> b =
        CompletableFuture.supplyAsync(() -> startAsSeparateInstance(db), instances);
    List<ConfigurableApplicationContext> started = new ArrayList<>();
    int failed = 0;
    for (CompletableFuture<ConfigurableApplicationContext> f : List.of(a, b)) {
      try {
        started.add(f.join());
      } catch (RuntimeException e) {
        failed++;
      }
    }
    try {
      assertThat(started).as("at least one instance starts").isNotEmpty();
      assertThat(
              query(
                  db,
                  "SELECT id FROM databasechangelog GROUP BY id, author, filename"
                      + " HAVING count(*) > 1"))
          .isEmpty();
      for (int i = 0; i < failed; i++) {
        try (ConfigurableApplicationContext retry = AppRunner.start(db, "test")) {
          assertThat(retry.isActive()).isTrue();
        }
      }
    } finally {
      started.forEach(ConfigurableApplicationContext::close);
      instances.shutdown();
    }
    assertThat(query(db, "SELECT id FROM databasechangelog WHERE id = '" + FIXTURE_CHANGESET + "'"))
        .hasSize(1);
  }

  /** Starts the service on the current thread with a Liquibase scope stack of its own. */
  private static ConfigurableApplicationContext startAsSeparateInstance(String db) {
    Scope.setScopeManager(new SingletonScopeManager());
    return AppRunner.start(db, "test");
  }

  @Test
  @Tag("AC-S1-F01-007-05")
  @Tag("AC-S3-F23-002-03")
  void defaultMigrationsCreateNoSampleRows() throws Exception {
    // The default profile runs the production master changelog with no Liquibase context.
    String db = SharedPostgres.freshDatabase();
    try (Connection c = SharedPostgres.connect(db)) {
      Liquibase liquibase =
          new Liquibase(
              "db/changelog/db.changelog-master.xml",
              new ClassLoaderResourceAccessor(),
              new JdbcConnection(c));
      liquibase.update(new Contexts(), new LabelExpression());
    }
    List<String> tables =
        query(
            db,
            "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'"
                + " AND table_type = 'BASE TABLE'"
                + " AND table_name NOT IN ('databasechangelog', 'databasechangeloglock')");
    // Reference data the ERD requires a migration to insert (ERD v1 §7) is not sample data: the
    // table must hold exactly those rows. Every other table must be empty.
    assertThat(tables).contains(REFERENCE_TABLE, FINANCE_FENCE);
    for (String table : tables) {
      if (table.equals(REFERENCE_TABLE)) {
        assertThat(query(db, "SELECT code FROM role ORDER BY code"))
            .as("rows in %s", table)
            .containsExactlyElementsOf(REFERENCE_ROLES);
      } else if (table.equals(FINANCE_FENCE)) {
        // Finance's publication fence is a technical singleton its first changeset inserts
        // (finance/000), not sample data: exactly one row, every position at zero.
        assertThat(
                query(
                    db,
                    "SELECT id || '|' || ledger_revision || '|' || last_notice_position || '|'"
                        + " || last_readiness_position FROM "
                        + table))
            .as("rows in %s", table)
            .containsExactly("1|0|0|0");
      } else {
        assertThat(query(db, "SELECT count(*)::text FROM " + table))
            .as("rows in %s", table)
            .containsExactly("0");
      }
    }
  }

  private static final String REFERENCE_TABLE = "role";
  private static final String FINANCE_FENCE = "finance_publication_fence";
  private static final List<String> REFERENCE_ROLES =
      List.of(
          "ACCOMMODATION_STAFF",
          "FINANCE_STAFF",
          "HOUSING_MANAGER",
          "MAINTENANCE_STAFF",
          "STUDENT",
          "SYSTEM_ADMINISTRATOR");

  @Test
  @Tag("AC-S1-F01-007-01")
  @Tag("AC-S3-F23-002-02")
  void aChangesetThatFailsHalfwayIsNeitherRecordedNorPartlyApplied(@TempDir Path dir)
      throws Exception {
    String db = SharedPostgres.freshDatabase();
    Path broken = dir.resolve("halfway.xml");
    Files.writeString(
        broken,
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <databaseChangeLog xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
            xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog https://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-latest.xsd"
            logicalFilePath="tests/halfway.xml">
          <changeSet id="halfway-001" author="dms-tests">
            <createTable tableName="halfway_table">
              <column name="id" type="uuid"><constraints primaryKey="true"/></column>
            </createTable>
            <sql>THIS IS NOT SQL</sql>
          </changeSet>
        </databaseChangeLog>
        """);
    assertThatThrownBy(() ->
            AppRunner.start(
                db, "test", "spring.liquibase.change-log=file:" + broken.toAbsolutePath()))
        // The failure must come from executing the broken statement, not from parsing the file.
        .hasStackTraceContaining("THIS IS NOT SQL");
    assertThat(query(db, "SELECT id FROM databasechangelog WHERE id = 'halfway-001'")).isEmpty();
    assertThat(tableExists(db, "halfway_table")).isFalse();
  }

  private static boolean tableExists(String db, String table) throws SQLException {
    return !query(
            db,
            "SELECT table_name FROM information_schema.tables WHERE table_name = '" + table + "'")
        .isEmpty();
  }

  private static List<String> query(String db, String sql) throws SQLException {
    List<String> rows = new ArrayList<>();
    try (Connection c = SharedPostgres.connect(db)) {
      if (sql.contains("databasechangelog") && !changelogExists(c)) {
        return rows;
      }
      try (Statement s = c.createStatement();
          ResultSet r = s.executeQuery(sql)) {
        while (r.next()) {
          rows.add(r.getString(1));
        }
      }
    }
    return rows;
  }

  private static boolean changelogExists(Connection c) throws SQLException {
    try (Statement s = c.createStatement();
        ResultSet r =
            s.executeQuery(
                "SELECT 1 FROM information_schema.tables WHERE table_name = 'databasechangelog'")) {
      return r.next();
    }
  }
}
