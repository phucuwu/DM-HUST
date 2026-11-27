package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {
  private final DatabaseUrlEnvironmentPostProcessor processor =
      new DatabaseUrlEnvironmentPostProcessor();

  @Test
  void mapsCredentialsAndRequiresTls() {
    MockEnvironment env =
        new MockEnvironment()
            .withProperty("DATABASE_URL", "postgres://user:p%40ss+word@db.example:5432/app");
    processor.postProcessEnvironment(env, null);
    assertThat(env.getProperty("DB_URL"))
        .isEqualTo("jdbc:postgresql://db.example:5432/app?sslmode=require");
    assertThat(env.getProperty("DB_USERNAME")).isEqualTo("user");
    assertThat(env.getProperty("DB_PASSWORD")).isEqualTo("p@ss+word");
  }

  @Test
  void keepsBracketedIpv6HostSingleBracketed() {
    MockEnvironment withPort =
        new MockEnvironment()
            .withProperty("DATABASE_URL", "postgresql://user:p%40ss@[2001:db8::1]:5432/app");
    processor.postProcessEnvironment(withPort, null);
    assertThat(withPort.getProperty("DB_URL"))
        .isEqualTo("jdbc:postgresql://[2001:db8::1]:5432/app?sslmode=require");
    assertThat(withPort.getProperty("DB_USERNAME")).isEqualTo("user");
    assertThat(withPort.getProperty("DB_PASSWORD")).isEqualTo("p@ss");

    MockEnvironment withoutPort =
        new MockEnvironment().withProperty("DATABASE_URL", "postgres://user:pass@[::1]/app");
    processor.postProcessEnvironment(withoutPort, null);
    assertThat(withoutPort.getProperty("DB_URL"))
        .isEqualTo("jdbc:postgresql://[::1]/app?sslmode=require");
  }

  @Test
  void mapsIpv4HostWithoutBracketsAndRequiresTls() {
    MockEnvironment env =
        new MockEnvironment().withProperty("DATABASE_URL", "postgres://user:pass@127.0.0.1/app");
    processor.postProcessEnvironment(env, null);
    assertThat(env.getProperty("DB_URL"))
        .isEqualTo("jdbc:postgresql://127.0.0.1/app?sslmode=require");
  }

  @Test
  void explicitDatabaseSettingsTakePrecedence() {
    MockEnvironment env =
        new MockEnvironment()
            .withProperty("DATABASE_URL", "postgres://u:p@host/db")
            .withProperty("DB_URL", "jdbc:postgresql://other/db");
    processor.postProcessEnvironment(env, null);
    assertThat(env.getProperty("DB_URL")).isEqualTo("jdbc:postgresql://other/db");
  }

  @Test
  void invalidUrlDoesNotExposeCredentials() {
    MockEnvironment env =
        new MockEnvironment().withProperty("DATABASE_URL", "postgres://user:secret@host/db?bad=1");
    assertThatThrownBy(() -> processor.postProcessEnvironment(env, null))
        .hasMessageNotContaining("secret")
        .hasMessageContaining("DATABASE_URL");
  }

  @Test
  void invalidIpv6UrlDoesNotExposeCredentials() {
    MockEnvironment env =
        new MockEnvironment().withProperty("DATABASE_URL", "postgres://user:secret@[::1]/db?bad=1");
    assertThatThrownBy(() -> processor.postProcessEnvironment(env, null))
        .hasMessageNotContaining("secret")
        .hasMessageContaining("DATABASE_URL");
  }
}
