package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers {@link StudentAuthorizationInterceptor} for student module routes. */
@Configuration(proxyBeanMethods = false)
class StudentWebConfig implements WebMvcConfigurer {

  private final StudentAuthorizationInterceptor authorization;

  StudentWebConfig(StudentAuthorizationInterceptor authorization) {
    this.authorization = authorization;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(authorization);
  }
}
