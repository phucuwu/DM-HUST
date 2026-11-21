package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

class ComposeBindingTest {

  @Test
  @Tag("AC-S1-F01-001-03")
  @SuppressWarnings("unchecked")
  void everyPublishedPortIsBoundToLocalhost() throws Exception {
    Map<String, Object> compose;
    try (Reader reader = Files.newBufferedReader(Path.of("compose.yaml"))) {
      compose = new Yaml().load(reader);
    }
    Map<String, Map<String, Object>> services =
        (Map<String, Map<String, Object>>) compose.get("services");
    assertThat(services).isNotEmpty();
    services.forEach((name, service) -> {
      List<Object> ports = (List<Object>) service.getOrDefault("ports", List.of());
      assertThat(ports).allSatisfy(p -> assertThat(String.valueOf(p)).startsWith("127.0.0.1:"));
    });
  }
}
