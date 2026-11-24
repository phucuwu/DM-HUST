package vn.edu.hust.dmhust.modules.identity.infrastructure.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.application.bootstrap.command.SeedStaffAccountsHandler;
import vn.edu.hust.dmhust.modules.identity.application.bootstrap.command.SeedStaffAccountsHandler.Seed;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;

/**
 * Seeds the demo staff accounts at start-up, in the {@code local} and {@code shared-dev} profiles
 * only: production never seeds staff (DEC §4.5, AR-3). The variables have no default.
 */
// TRACE: US-S1-F02-004 AC-S1-F02-004-01 AC-S1-F02-004-02
@Component
@Profile({"local", "shared-dev"})
public class StaffSeedRunner implements ApplicationRunner {

  private final SeedStaffAccountsHandler seeder;
  private final List<Seed> seeds;

  public StaffSeedRunner(
      SeedStaffAccountsHandler seeder,
      @Value("${DMS_SEED_HOUSING_MANAGER_EMAIL:#{null}}") String managerEmail,
      @Value("${DMS_SEED_HOUSING_MANAGER_FULL_NAME:#{null}}") String managerName,
      @Value("${DMS_SEED_HOUSING_MANAGER_PASSWORD:#{null}}") String managerPassword,
      @Value("${DMS_SEED_ACCOMMODATION_STAFF_EMAIL:#{null}}") String staffEmail,
      @Value("${DMS_SEED_ACCOMMODATION_STAFF_FULL_NAME:#{null}}") String staffName,
      @Value("${DMS_SEED_ACCOMMODATION_STAFF_PASSWORD:#{null}}") String staffPassword) {
    this.seeder = seeder;
    this.seeds =
        List.of(
            new Seed(
                "DMS_SEED_HOUSING_MANAGER",
                RoleCode.HOUSING_MANAGER,
                managerEmail,
                managerName,
                managerPassword),
            new Seed(
                "DMS_SEED_ACCOMMODATION_STAFF",
                RoleCode.ACCOMMODATION_STAFF,
                staffEmail,
                staffName,
                staffPassword));
  }

  @Override
  public void run(ApplicationArguments args) {
    seeder.seed(seeds);
  }
}
