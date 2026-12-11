package vn.edu.hust.dmhust.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.DmsApplication;

/** Starts the real application, the way the service starts, against a given configuration. */
public final class AppRunner {

  private AppRunner() {}

  /** The three database settings pointing at {@code jdbcUrl} in the shared container. */
  public static Map<String, String> database(String jdbcUrl) {
    Map<String, String> props = new LinkedHashMap<>();
    props.put("DB_URL", jdbcUrl);
    props.put("DB_USERNAME", SharedPostgres.CONTAINER.getUsername());
    props.put("DB_PASSWORD", SharedPostgres.CONTAINER.getPassword());
    return props;
  }

  /**
   * Starts with exactly {@code props}. They are passed as command-line arguments, which outrank
   * every profile file, as an operator's environment does. A local {@code .env} file is ignored so
   * a developer's file cannot change a test ({@link IgnoreLocalEnvFile}).
   */
  public static ConfigurableApplicationContext start(
      Map<String, String> props, String profile, Class<?>... extraSources) {
    return run(WebApplicationType.NONE, props, profile, extraSources);
  }

  /**
   * Starts the real web server on a random free port, as {@link #start(Map, String, Class[])} does
   * otherwise. {@link #baseUrl} gives its address.
   */
  public static ConfigurableApplicationContext startWeb(Map<String, String> props, String profile) {
    Map<String, String> all = new LinkedHashMap<>(props);
    all.put("server.port", "0");
    // A web application needs a signing key (S1-F02); a test may pass its own.
    all.putIfAbsent("DMS_JWT_SIGNING_KEY", TestKeys.randomJwtKey());
    all.putIfAbsent("DMS_RATE_LIMIT_KEY", TestKeys.randomJwtKey());
    return run(WebApplicationType.SERVLET, all, profile);
  }

  /** {@code http://localhost:<port>} of an application started with {@link #startWeb}. */
  public static String baseUrl(ConfigurableApplicationContext app) {
    return "http://localhost:" + app.getEnvironment().getProperty("local.server.port");
  }

  private static ConfigurableApplicationContext run(
      WebApplicationType type,
      Map<String, String> props,
      String profile,
      Class<?>... extraSources) {
    Map<String, String> all = new LinkedHashMap<>(props);
    List<Class<?>> sources = new ArrayList<>(List.of(DmsApplication.class));
    sources.addAll(List.of(extraSources));
    SpringApplicationBuilder builder =
        new SpringApplicationBuilder(sources.toArray(Class<?>[]::new)).web(type);
    if (profile != null) {
      builder.profiles(profile);
    }
    return builder.run(
        all.entrySet().stream()
            .map(e -> "--" + e.getKey() + "=" + e.getValue())
            .toArray(String[]::new));
  }

  /**
   * Starts against {@code jdbcUrl}; each {@code key=value} in {@code overrides} replaces a default.
   */
  public static ConfigurableApplicationContext start(
      String jdbcUrl, String profile, Class<?>[] extraSources, String... overrides) {
    Map<String, String> props = database(jdbcUrl);
    for (String o : overrides) {
      int i = o.indexOf('=');
      props.put(o.substring(0, i), o.substring(i + 1));
    }
    return start(props, profile, extraSources);
  }

  public static ConfigurableApplicationContext start(
      String jdbcUrl, String profile, String... overrides) {
    return start(jdbcUrl, profile, new Class<?>[0], overrides);
  }
}
