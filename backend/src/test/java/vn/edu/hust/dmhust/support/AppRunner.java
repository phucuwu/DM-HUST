package vn.edu.hust.dmhust.support;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.DmsApplication;

/** Starts the real application against a given database, the way the service starts. */
public final class AppRunner {

  private AppRunner() {}

  public static ConfigurableApplicationContext start(
      String jdbcUrl, String profile, Class<?>[] extraSources, String... extraProperties) {
    List<String> props = new ArrayList<>();
    props.add("DB_URL=" + jdbcUrl);
    props.add("DB_USERNAME=" + SharedPostgres.CONTAINER.getUsername());
    props.add("DB_PASSWORD=" + SharedPostgres.CONTAINER.getPassword());
    props.addAll(List.of(extraProperties));
    List<Class<?>> sources = new ArrayList<>(List.of(DmsApplication.class));
    sources.addAll(List.of(extraSources));
    SpringApplicationBuilder builder =
        new SpringApplicationBuilder(sources.toArray(Class<?>[]::new)).web(WebApplicationType.NONE);
    if (profile != null) {
      builder.profiles(profile);
    }
    // Passed as command-line arguments: they outrank every profile file, as an operator's
    // environment does. Builder default properties would be overridden by application-test.yml.
    return builder.run(props.stream().map(p -> "--" + p).toArray(String[]::new));
  }

  public static ConfigurableApplicationContext start(
      String jdbcUrl, String profile, String... extraProperties) {
    return start(jdbcUrl, profile, new Class<?>[0], extraProperties);
  }
}
