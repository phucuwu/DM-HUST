package vn.edu.hust.dmhust.platform.web;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers the platform's web mechanisms with Spring MVC. */
// TRACE: US-S1-F01-003 AC-S1-F01-003-04
@Configuration(proxyBeanMethods = false)
public class PlatformWebConfig implements WebMvcConfigurer {

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(new PageRequestResolver());
  }
}
