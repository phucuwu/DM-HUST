package vn.edu.hust.dmhust.modules.accommodation.infrastructure.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers {@link AccommodationAuthorizationInterceptor}. */
@Configuration(proxyBeanMethods = false)
class AccommodationWebConfig implements WebMvcConfigurer {

  private final AccommodationAuthorizationInterceptor authorization;

  AccommodationWebConfig(AccommodationAuthorizationInterceptor authorization) {
    this.authorization = authorization;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(authorization);
  }
}
