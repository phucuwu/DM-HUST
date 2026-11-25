package vn.edu.hust.dmhust.platform.web;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI document (research R6). It exists only where {@code dms.docs.public=true}, which only
 * {@code local} and {@code shared-dev} set. It lists implemented operations only, and always
 * documents the agreed envelope schemas, so a client can rely on them before any business operation
 * exists.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-06 AC-S1-F01-003-07
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.docs.public", havingValue = "true")
public class OpenApiConfig {

  static final List<Class<?>> ENVELOPE =
      List.of(ApiResponse.class, ApiErrorResponse.class, PageResponse.class);

  @Bean
  OpenAPI dmsOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("HUST Dormitory Management System API")
                .version("0.1.0")
                .description("Business routes live under /api, with no version segment."))
        .components(new Components());
  }

  @Bean
  OpenApiCustomizer envelopeSchemas() {
    return openApi -> {
      Components components = openApi.getComponents();
      if (components == null) {
        components = new Components();
        openApi.setComponents(components);
      }
      for (Class<?> type : ENVELOPE) {
        @SuppressWarnings("rawtypes")
        Map<String, Schema> schemas = ModelConverters.getInstance().readAll(type);
        schemas.forEach(components::addSchemas);
      }
    };
  }
}
