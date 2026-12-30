package vn.edu.hust.dmhust.platform.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityContribution;

/**
 * Documentation metadata for the published API reference (S3-F21, decision P-02 in record S3-02).
 * It adds descriptions and markers only; it changes no route, status, field or rule.
 *
 * <ul>
 *   <li>an operation of a controller switched on by a property says so ({@code x-dms-opt-in}) and
 *       names its default;
 *   <li>an operation the security chain opens says so ({@code x-dms-public: true}); every other
 *       operation carries the session-cookie security requirement;
 *   <li>the error responses that the platform produces for every operation of a kind (401 and 403
 *       when protected, 400 when it takes input, 404 when it has a path variable) are listed when
 *       the controller did not list them itself.
 * </ul>
 */
// TRACE: US-S3-F21-001 AC-S3-F21-001-01 AC-S3-F21-001-02
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "dms.docs.public", havingValue = "true")
public class OpenApiDocumentationCustomizer {

  static final String SESSION_SCHEME = "dmsSession";
  static final String OPT_IN = "x-dms-opt-in";
  static final String PUBLIC = "x-dms-public";
  private static final String ERROR_SCHEMA = "#/components/schemas/ApiErrorResponse";

  // TRACE: US-S3-F21-001 AC-S3-F21-001-01
  @Bean
  OperationCustomizer optInOperations() {
    return (operation, handler) -> {
      var condition =
          AnnotatedElementUtils.findMergedAnnotation(
              handler.getBeanType(), ConditionalOnProperty.class);
      if (condition == null) {
        return operation;
      }
      String[] names = condition.name().length > 0 ? condition.name() : condition.value();
      String property = String.join(", ", names);
      operation.addExtension(OPT_IN, property);
      String note =
          "Off by default: served only when `" + property + "=" + condition.havingValue() + "`.";
      operation.setDescription(
          operation.getDescription() == null || operation.getDescription().isBlank()
              ? note
              : operation.getDescription() + "\n\n" + note);
      return operation;
    };
  }

  // TRACE: US-S3-F21-001 AC-S3-F21-001-01 AC-S3-F21-001-02
  @Bean
  OpenApiCustomizer securityAndErrorResponses(
      ObjectProvider<PlatformSecurityContribution> contributions) {
    return openApi -> {
      Set<String> publicOperations =
          contributions
              .orderedStream()
              .flatMap(c -> c.publicEndpoints().stream())
              .map(e -> e.method().name() + " " + e.path())
              .collect(Collectors.toSet());
      Components components = openApi.getComponents();
      if (components == null) {
        components = new Components();
        openApi.setComponents(components);
      }
      components.addSecuritySchemes(
          SESSION_SCHEME,
          new SecurityScheme()
              .type(SecurityScheme.Type.APIKEY)
              .in(SecurityScheme.In.COOKIE)
              .name("access_token")
              .description(
                  "The HttpOnly access_token cookie set by sign-in. Unsafe requests also send"
                      + " the X-XSRF-TOKEN header with the XSRF-TOKEN cookie value."));
      if (openApi.getPaths() == null) {
        return;
      }
      openApi
          .getPaths()
          .forEach((path, item) ->
              operations(item)
                  .forEach((method, operation) ->
                      document(
                          path,
                          method,
                          operation,
                          publicOperations.contains(method + " " + path))));
    };
  }

  static void document(String path, String method, Operation operation, boolean open) {
    ApiResponses responses = operation.getResponses();
    if (responses == null) {
      responses = new ApiResponses();
      operation.setResponses(responses);
    }
    if (open) {
      operation.addExtension(PUBLIC, true);
      operation.setSecurity(new ArrayList<>());
    } else {
      operation.setSecurity(List.of(new SecurityRequirement().addList(SESSION_SCHEME)));
      add(responses, "401", "Not signed in, or the session expired (`AUTH_REQUIRED`).");
      add(
          responses,
          "403",
          "Refused: the caller lacks the operation permission or the record scope, an unsafe"
              + " request has no valid CSRF token, or an account gate is open (forced password"
              + " change, student profile not yet approved).");
    }
    boolean takesInput =
        operation.getRequestBody() != null
            || (operation.getParameters() != null && !operation.getParameters().isEmpty());
    if (takesInput) {
      add(responses, "400", "Invalid input; the error envelope names the fields.");
    }
    if (path.contains("{")) {
      add(responses, "404", "No such record, or one the caller may not see.");
    }
  }

  private static void add(ApiResponses responses, String status, String description) {
    if (responses.containsKey(status)) {
      return;
    }
    responses.addApiResponse(
        status,
        new io.swagger.v3.oas.models.responses.ApiResponse()
            .description(description)
            .content(
                new Content()
                    .addMediaType(
                        "application/json",
                        new MediaType().schema(new Schema<>().$ref(ERROR_SCHEMA)))));
  }

  private static Map<String, Operation> operations(PathItem item) {
    Map<String, Operation> out = new java.util.LinkedHashMap<>();
    item.readOperationsMap()
        .forEach((method, operation) -> out.put(method.name().toUpperCase(Locale.ROOT), operation));
    return out;
  }
}
