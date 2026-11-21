package vn.edu.hust.dmhust.platform.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.schemafixture.SchemaFixtureConfig;

/** AC-S1-F01-007-04: Hibernate validates the schema and never creates or alters it. */
class SchemaValidationIT {

  @Test
  @Tag("AC-S1-F01-007-04")
  void aMappingWithoutAChangesetStopsStartupAndCreatesNothing() throws Exception {
    String db = SharedPostgres.freshDatabase();
    assertThatThrownBy(
            () -> AppRunner.start(db, "test", new Class<?>[] {SchemaFixtureConfig.class}))
        .hasStackTraceContaining("schema_fixture_missing");
    try (Connection c = SharedPostgres.connect(db);
        Statement s = c.createStatement();
        ResultSet r =
            s.executeQuery(
                "SELECT 1 FROM information_schema.tables"
                    + " WHERE table_name = 'schema_fixture_missing'")) {
      assertThat(r.next()).isFalse();
    }
  }
}
