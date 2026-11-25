package vn.edu.hust.dmhust.platform.observability;

import jakarta.servlet.DispatcherType;
import java.util.EnumSet;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Registers {@link RequestCorrelationFilter} ahead of Spring Security's filter chain. */
// TRACE: US-S1-F01-009 AC-S1-F01-009-04
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class RequestCorrelationConfig {

  @Bean
  FilterRegistrationBean<RequestCorrelationFilter> requestCorrelationFilterRegistration() {
    FilterRegistrationBean<RequestCorrelationFilter> registration = new FilterRegistrationBean<>();
    registration.setFilter(new RequestCorrelationFilter());
    registration.setName("requestCorrelationFilter");
    registration.addUrlPatterns("/*");
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    registration.setDispatcherTypes(
        EnumSet.of(DispatcherType.REQUEST, DispatcherType.ERROR, DispatcherType.ASYNC));
    return registration;
  }
}
