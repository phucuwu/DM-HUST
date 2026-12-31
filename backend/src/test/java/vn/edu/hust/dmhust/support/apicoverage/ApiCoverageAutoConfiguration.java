package vn.edu.hust.dmhust.support.apicoverage;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Test-only: every MockMvc built by Spring Boot records its calls (S3-F21 US-S3-F21-002). Listed in
 * {@code src/test/resources/META-INF/spring/...AutoConfiguration.imports}; never on the main
 * classpath.
 */
@AutoConfiguration
@ConditionalOnClass(MockMvcBuilderCustomizer.class)
public class ApiCoverageAutoConfiguration {

  private static final ApiCallRecorder RECORDER = ApiCallRecorder.forThisJvm();

  @Bean
  MockMvcBuilderCustomizer apiCallRecording() {
    return builder -> builder.alwaysDo(RECORDER);
  }
}
