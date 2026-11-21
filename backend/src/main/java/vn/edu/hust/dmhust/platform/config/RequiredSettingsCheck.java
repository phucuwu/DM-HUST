package vn.edu.hust.dmhust.platform.config;

import java.util.List;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;

/**
 * Stops startup when a required setting is missing, naming the variable and never its value.
 *
 * <p>Without this check, Spring binds an unresolved {@code ${DB_PASSWORD}} literally and the
 * database rejects it with a generic authentication error. It runs while the context refreshes,
 * after every property source is known and before any connection is opened. Settings come only from
 * the environment or a git-ignored {@code .env} (Constitution III; AC-S1-F01-009-02).
 */
// TRACE: US-S1-F01-009 AC-S1-F01-009-02
public class RequiredSettingsCheck implements BeanFactoryPostProcessor, EnvironmentAware, Ordered {

  static final List<String> REQUIRED = List.of("DB_URL", "DB_USERNAME", "DB_PASSWORD");

  private Environment environment;

  @Override
  public void setEnvironment(Environment environment) {
    this.environment = environment;
  }

  @Override
  public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
    List<String> missing =
        REQUIRED.stream().filter(name -> !hasText(environment.getProperty(name))).toList();
    if (!missing.isEmpty()) {
      throw new IllegalStateException(
          "Missing required setting(s) "
              + String.join(", ", missing)
              + ". Set them in the environment or in backend/.env (see backend/.env.example).");
    }
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }
}
