package vn.edu.hust.dmhust.modules.occupancy.infrastructure.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.accommodation.contract.ResidencyOccupancyQuery;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery;
import vn.edu.hust.dmhust.modules.occupancy.application.port.read.OccupancyReadRepository;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

class OccupancySourceProfileTest {
  private final ApplicationContextRunner context =
      new ApplicationContextRunner()
          .withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
          .withUserConfiguration(SyntheticOccupancyReadRepositoryAdapter.class);

  @Test
  @Tag("AC-S1-F05-001-09")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void fixtureRequiresDevProfileAndExplicitOptIn() {
    context
        .withPropertyValues("spring.profiles.active=local")
        .run(c -> assertThat(c).doesNotHaveBean(OccupancyReadRepository.class));
    for (String profile :
        java.util.List.of("default", "production", "prod,local", "shared-dev,local")) {
      context
          .withPropertyValues("spring.profiles.active=" + profile, "dms.occupancy.synthetic=true")
          .run(c -> assertThat(c).doesNotHaveBean(OccupancyReadRepository.class));
    }
    context
        .withPropertyValues("spring.profiles.active=local", "dms.occupancy.synthetic=true")
        .run(c -> assertThat(c).hasSingleBean(OccupancyReadRepository.class));
  }

  @Test
  @Tag("AC-S1-F05-001-09")
  @Tag("BR-RM-40")
  @Tag("BR-RM-56")
  void realDataIsTheSourceUnlessTheFixtureIsAskedForAndTheFixtureNeverReplacesIt() {
    var both =
        context
            .withBean(RoomInventoryQuery.class, () -> mock(RoomInventoryQuery.class))
            .withBean(ResidencyOccupancyQuery.class, () -> mock(ResidencyOccupancyQuery.class))
            .withBean(AccommodationScope.class, () -> mock(AccommodationScope.class))
            .withBean(BusinessCalendar.class, () -> new BusinessCalendar(Clock.systemUTC()))
            .withUserConfiguration(LiveOccupancyReadRepositoryAdapter.class);
    for (String profile : java.util.List.of("default", "production", "local")) {
      both.withPropertyValues("spring.profiles.active=" + profile)
          .run(
              c -> assertThat(c.getBean(OccupancyReadRepository.class).source()).isEqualTo("LIVE"));
    }
    both.withPropertyValues("spring.profiles.active=local", "dms.occupancy.synthetic=true")
        .run(c ->
            assertThat(c.getBean(OccupancyReadRepository.class).source())
                .isEqualTo("SYNTHETIC_DEV_ONLY"));
    both.withPropertyValues("spring.profiles.active=production", "dms.occupancy.synthetic=true")
        .run(c -> assertThat(c).doesNotHaveBean(OccupancyReadRepository.class));
  }
}
