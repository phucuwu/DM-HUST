package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

class RequiredSettingsCheckTest {

  private static final String[] DB_PROPS = {
    "DB_URL=jdbc:postgresql://localhost:5432/dms", "DB_USERNAME=dms", "DB_PASSWORD=secret"
  };

  @Test
  void nonWebContextDoesNotRequireJwtSigningKey() {
    new ApplicationContextRunner()
        .withUserConfiguration(PlatformConfiguration.class)
        .withPropertyValues(DB_PROPS)
        .run(context -> assertThat(context).hasNotFailed());
  }

  @Test
  void nonWebContextWithJwtCodecBeanRequiresJwtSigningKey() {
    new ApplicationContextRunner()
        .withUserConfiguration(PlatformConfiguration.class)
        .withBean("dmsJwtCodec", Object.class, Object::new)
        .withPropertyValues(DB_PROPS)
        .run(context ->
            assertThat(context)
                .hasFailed()
                .getFailure()
                .hasMessageContaining(RequiredSettingsCheck.JWT_SIGNING_KEY));
  }

  @Test
  void webContextRequiresJwtSigningKey() {
    new WebApplicationContextRunner()
        .withUserConfiguration(PlatformConfiguration.class)
        .withPropertyValues(DB_PROPS)
        .run(context ->
            assertThat(context)
                .hasFailed()
                .getFailure()
                .hasMessageContaining(RequiredSettingsCheck.JWT_SIGNING_KEY));
  }

  @Test
  void webContextStartsWhenJwtSigningKeyIsPresent() {
    new WebApplicationContextRunner()
        .withUserConfiguration(PlatformConfiguration.class)
        .withPropertyValues(DB_PROPS)
        .withPropertyValues("DMS_JWT_SIGNING_KEY=test-signing-key", "DMS_RATE_LIMIT_KEY=test-key")
        .run(context -> assertThat(context).hasNotFailed());
  }

  // TRACE: US-S2-F12-011 AC-S2-F12-011-05
  @Test
  void webContextFailsWithoutTheRateLimitKeyAndNamesIt() {
    new WebApplicationContextRunner()
        .withUserConfiguration(PlatformConfiguration.class)
        .withPropertyValues(DB_PROPS)
        .withPropertyValues("DMS_JWT_SIGNING_KEY=test-signing-key")
        .run(context ->
            assertThat(context)
                .hasFailed()
                .getFailure()
                .hasMessageContaining(RequiredSettingsCheck.RATE_LIMIT_KEY));
  }
}
