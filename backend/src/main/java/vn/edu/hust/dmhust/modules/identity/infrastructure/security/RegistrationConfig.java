package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.edu.hust.dmhust.modules.identity.domain.PasswordPolicy;

/**
 * The password policy over the bundled common-password list (research B2) and the registration
 * limit (research B5). A missing list stops startup; the policy is never skipped.
 */
// TRACE: US-S1-F02-010 AC-S1-F02-010-03 AC-S1-F02-010-11
@Configuration(proxyBeanMethods = false)
public class RegistrationConfig {

  @Bean
  PasswordPolicy passwordPolicy() {
    return PasswordPolicy.withBundledList();
  }

  @Bean
  RegistrationRateLimiter registrationRateLimiter(
      @Value("${dms.registration.rate-limit:10}") int limit,
      @Value("${dms.registration.rate-window:PT1H}") Duration window,
      @Value("${dms.registration.trusted-proxies:}") String trustedProxies,
      Clock clock) {
    return new RegistrationRateLimiter(limit, window, trustedProxies, clock);
  }
}
