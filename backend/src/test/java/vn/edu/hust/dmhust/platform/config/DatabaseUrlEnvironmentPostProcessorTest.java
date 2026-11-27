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
}
