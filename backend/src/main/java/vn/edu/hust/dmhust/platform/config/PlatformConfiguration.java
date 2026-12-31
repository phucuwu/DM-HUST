package vn.edu.hust.dmhust.platform.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registers platform-wide startup checks. */
@Configuration(proxyBeanMethods = false)
public class PlatformConfiguration {

  @Bean
  static RequiredSettingsCheck requiredSettingsCheck() {
    return new RequiredSettingsCheck();
  }

  @Bean
  static DatabaseStartupWait databaseStartupWait() {
    return new DatabaseStartupWait();
  }
}
