package vn.edu.hust.dmhust.platform.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.web.context.WebApplicationContext;

/**
 * Stops startup when a required setting is missing, naming the variable and never its value.
 *
 * <p>Without this check, Spring binds an unresolved {@code ${DB_PASSWORD}} literally and the
 * database rejects it with a generic authentication error. It runs while the context refreshes,
 * after every property source is known and before any connection is opened. Settings come only from
 * the environment or a git-ignored {@code .env} (Constitution III; AC-S1-F01-009-02).
 */
// TRACE: US-S1-F01-009 AC-S1-F01-009-02
public class RequiredSettingsCheck
    implements BeanFactoryPostProcessor, EnvironmentAware, ApplicationContextAware, Ordered {

  static final List<String> REQUIRED = List.of("DB_URL", "DB_USERNAME", "DB_PASSWORD");
  static final String JWT_SIGNING_KEY = "DMS_JWT_SIGNING_KEY";
  private static final String JWT_CODEC_BEAN = "dmsJwtCodec";

  private Environment environment;
  private ApplicationContext applicationContext;

  @Override
  public void setEnvironment(Environment environment) {
    this.environment = environment;
  }

  @Override
  public void setApplicationContext(ApplicationContext applicationContext) {
    this.applicationContext = applicationContext;
  }

  @Override
  public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
    List<String> required = new ArrayList<>(REQUIRED);
    if (isWebOrJwtActive(beanFactory)) {
      required.add(JWT_SIGNING_KEY);
      required.add(RATE_LIMIT_KEY);
    }
    List<String> missing =
        required.stream().filter(name -> !hasText(environment.getProperty(name))).toList();
    if (!missing.isEmpty()) {
      throw new IllegalStateException(
          "Missing required setting(s) "
              + String.join(", ", missing)
              + ". Set them in the environment or in backend/.env (see backend/.env.example).");
    }
  }

  private boolean isWebOrJwtActive(ConfigurableListableBeanFactory beanFactory) {
    return applicationContext instanceof WebApplicationContext
        || (beanFactory != null && beanFactory.containsBeanDefinition(JWT_CODEC_BEAN));
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }

  /** The rate-limit HMAC secret, required with the web application since S2-F12 slice S5. */
  static final String RATE_LIMIT_KEY = "DMS_RATE_LIMIT_KEY";
}
