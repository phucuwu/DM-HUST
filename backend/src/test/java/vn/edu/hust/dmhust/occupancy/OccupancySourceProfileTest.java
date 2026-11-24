package vn.edu.hust.dmhust.occupancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.occupancy.domain.repository.read.OccupancySource;
import vn.edu.hust.dmhust.modules.occupancy.infrastructure.persistence.SyntheticOccupancySource;

class OccupancySourceProfileTest {
  private final ApplicationContextRunner context =
      new ApplicationContextRunner()
          .withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
          .withUserConfiguration(SyntheticOccupancySource.class);

  @Test
  @Tag("AC-S1-F05-001-09")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void fixtureRequiresDevProfileAndExplicitOptIn() {
    context
        .withPropertyValues("spring.profiles.active=local")
        .run(c -> assertThat(c).doesNotHaveBean(OccupancySource.class));
    for (String profile :
        java.util.List.of("default", "production", "prod,local", "shared-dev,local")) {
      context
          .withPropertyValues("spring.profiles.active=" + profile, "dms.occupancy.synthetic=true")
          .run(c -> assertThat(c).doesNotHaveBean(OccupancySource.class));
    }
    context
        .withPropertyValues("spring.profiles.active=local", "dms.occupancy.synthetic=true")
        .run(c -> assertThat(c).hasSingleBean(OccupancySource.class));
  }
}
