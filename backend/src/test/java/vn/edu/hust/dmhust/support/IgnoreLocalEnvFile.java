package vn.edu.hust.dmhust.support;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;

/**
 * Keeps a developer's {@code backend/.env} out of every application the tests start.
 *
 * <p>{@code application.yml} imports {@code optional:file:.env}, and the tests run from {@code
 * backend/}, so the file the README asks developers to create used to reach the tests. With only
 * the documented database settings in it, {@code StartupFailureIT} failed because the file supplied
 * the {@code DB_PASSWORD} the test removes; bootstrap or seed settings broke {@code BootstrapIT}.
 * Overriding {@code spring.config.import} cannot cancel an import declared inside {@code
 * application.yml}, so this drops the imported property source after config data has loaded.
 * Registered for tests only in {@code src/test/resources/META-INF/spring.factories}.
 */
public class IgnoreLocalEnvFile implements EnvironmentPostProcessor, Ordered {

  /** Spring names the source "Config resource 'file [.env]' via location '...'". */
  static final Pattern ENV_FILE_SOURCE =
      Pattern.compile("^Config resource 'file \\[(.*[\\\\/])?\\.env\\]'.*");

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    List<String> names =
        environment.getPropertySources().stream()
            .map(PropertySource::getName)
            .filter(name -> ENV_FILE_SOURCE.matcher(name).matches())
            .toList();
    names.forEach(environment.getPropertySources()::remove);
  }

  /** After {@code ConfigDataEnvironmentPostProcessor}, which loads the file. */
  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
