package vn.edu.hust.dmhust.modules.occupancy;

import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** A dedicated PostgreSQL test database. CI provisions it through Testcontainers. */
public final class OccupancyTestDatabase {
  public static final DriverManagerDataSource DATA = open();

  private static DriverManagerDataSource open() {
    String url = System.getenv("DMS_OCCUPANCY_TEST_DB_URL");
    if (url == null) {
      return new DriverManagerDataSource(
          SharedPostgres.freshDatabase(),
          SharedPostgres.CONTAINER.getUsername(),
          SharedPostgres.CONTAINER.getPassword());
    }
    return new DriverManagerDataSource(
        url,
        System.getenv("DMS_OCCUPANCY_TEST_DB_USER"),
        System.getenv("DMS_OCCUPANCY_TEST_DB_PASSWORD"));
  }

  public static void loadFixture() {
    new ResourceDatabasePopulator(new FileSystemResource(Path.of("dev/occupancy/fixture.sql")))
        .execute(DATA);
  }

  private OccupancyTestDatabase() {}
}
