package vn.edu.hust.dmhust.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;

class IgnoreLocalEnvFileTest {

  @Test
  void dropsTheImportedEnvFileAndKeepsEveryOtherSource() {
    StandardEnvironment environment = new StandardEnvironment();
    String envFile = "Config resource 'file [.env]' via location 'optional:file:.env[.properties]'";
    String absolute =
        "Config resource 'file [C:\\work\\backend\\.env]' via location 'optional:file:.env'";
    String yaml =
        "Config resource 'class path resource [application.yml]' via location 'optional:classpath:/'";
    String example = "Config resource 'file [.env.example]' via location 'optional:file:x'";
    for (String name : new String[] {envFile, absolute, yaml, example}) {
      environment.getPropertySources().addLast(new MapPropertySource(name, Map.of("k", "v")));
    }

    new IgnoreLocalEnvFile().postProcessEnvironment(environment, null);

    assertThat(environment.getPropertySources().stream().map(PropertySource::getName))
        .doesNotContain(envFile, absolute)
        .contains(yaml, example, "systemEnvironment");
  }
}
