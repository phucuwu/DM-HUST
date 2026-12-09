package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AC-S1-F02-001-05 (BR-AUTH-85): no route can create or promote an administrator, and no profile
 * file carries a bootstrap email or password. The packaged OpenAPI document lists exactly the
 * implemented operations ({@code OpenApiContentIT}); the empty-database start without variables is
 * {@code BootstrapIT}.
 */
class NoAdministratorBackdoorTest {

  @Test
  @Tag("AC-S1-F02-001-05")
  @Tag("BR-AUTH-85")
  void noHandlerCreatesAnAccountOrAssignsARole() throws Exception {
    List<String> routes = productionRoutes();
    assertThat(routes).isNotEmpty();
    assertThat(routes.stream().filter(r -> r.split(" ", 2)[1].startsWith("/api/accounts")))
        .as("account management routes")
        .containsExactlyInAnyOrder(
            "POST /api/accounts/{accountId}/password-reset",
            "POST /api/accounts/{accountId}/deactivate",
            "POST /api/accounts/{accountId}/reactivate");
    // S2-F12 (AC-S2-F12-001-01, 002-01; BSP Account and Profile Administration): staff accounts and
    // their roles are managed only by a System Administrator, through exactly these two routes,
    // whose operations are granted to that role alone. Initial administrator provisioning stays
    // unreachable over HTTP (BR-AUTH-85).
    assertThat(routes.stream().filter(r -> r.split(" ", 2)[1].startsWith("/api/staff-accounts")))
        .as("staff administration routes")
        .containsExactlyInAnyOrder(
            "POST /api/staff-accounts",
            "PUT /api/staff-accounts/{accountId}/roles",
            "GET /api/staff-accounts");
    assertThat(routes)
        .noneMatch(r -> r.contains(" /api/admin/") || r.endsWith(" /api/admin"))
        .noneMatch(r -> r.toLowerCase().contains("bootstrap"))
        .noneMatch(r ->
            r.toLowerCase().contains("role")
                && !r.equals("PUT /api/staff-accounts/{accountId}/roles"))
        .noneMatch(r -> r.toLowerCase().contains("promote"));
  }

  @Test
  @Tag("AC-S1-F02-001-05")
  @Tag("BR-AUTH-85")
  void noProfileFileGivesTheBootstrapVariablesAValue() throws IOException {
    Pattern bootstrap = Pattern.compile("DMS_BOOTSTRAP_ADMIN_\\w+\\s*[:=]\\s*(\\S*)");
    Pattern defaulted = Pattern.compile("\\$\\{DMS_BOOTSTRAP_ADMIN_\\w+:");
    try (Stream<Path> files = Files.list(Path.of("src/main/resources"))) {
      for (Path file :
          files.filter(f -> f.getFileName().toString().startsWith("application")).toList()) {
        String text = Files.readString(file);
        assertThat(defaulted.matcher(text).find()).as(file.toString()).isFalse();
        Matcher m = bootstrap.matcher(text);
        while (m.find()) {
          assertThat(m.group(1)).as(file + ": " + m.group()).isEmpty();
        }
      }
    }
  }

  private static List<String> productionRoutes() throws ClassNotFoundException {
    ClassPathScanningCandidateComponentProvider scanner =
        new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
    List<String> routes = new ArrayList<>();
    for (BeanDefinition candidate : scanner.findCandidateComponents("vn.edu.hust.dmhust")) {
      Class<?> type = Class.forName(candidate.getBeanClassName());
      RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
      String prefix = base == null || base.path().length == 0 ? "" : base.path()[0];
      for (Method method : type.getDeclaredMethods()) {
        RequestMapping mapping =
            AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
        if (mapping == null) {
          continue;
        }
        String path = mapping.path().length == 0 ? "" : mapping.path()[0];
        String verb = mapping.method().length == 0 ? "ANY" : mapping.method()[0].name();
        routes.add(verb + " " + prefix + path);
      }
    }
    return routes;
  }
}
