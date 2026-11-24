package vn.edu.hust.dmhust.modules.identity.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.application.bootstrap.command.BootstrapAdministratorHandler;

/**
 * Runs the administrator bootstrap once per start-up, from the start-up environment only
 * (AC-S1-F02-001-05): no HTTP route, request parameter, header or profile flag reaches it, and the
 * variables have no default.
 */
// TRACE: US-S1-F02-001 AC-S1-F02-001-01 AC-S1-F02-001-05
@Component
public class BootstrapRunner implements ApplicationRunner {

  private final BootstrapAdministratorHandler bootstrap;
  private final BootstrapAdministratorHandler.Settings settings;

  public BootstrapRunner(
      BootstrapAdministratorHandler bootstrap,
      @Value("${DMS_BOOTSTRAP_ADMIN_EMAIL:#{null}}") String email,
      @Value("${DMS_BOOTSTRAP_ADMIN_PASSWORD:#{null}}") String password,
      @Value("${DMS_BOOTSTRAP_ADMIN_FULL_NAME:#{null}}") String fullName) {
    this.bootstrap = bootstrap;
    this.settings = new BootstrapAdministratorHandler.Settings(email, password, fullName);
  }

  @Override
  public void run(ApplicationArguments args) {
    bootstrap.run(settings);
  }
}
