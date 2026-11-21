package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Controller;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * AC-S1-F01-003-01: every route of every controller, production and test fixtures, starts with
 * {@code /api/} and has no version segment.
 */
class RoutingConventionTest {

  private static final Pattern VERSION_SEGMENT = Pattern.compile("^/api/v\\d+(/.*)?$");

  @Test
  @Tag("AC-S1-F01-003-01")
  void everyControllerRouteStartsWithApiAndHasNoVersion() throws Exception {
    List<Class<?>> controllers = controllers();
    // The fixtures prove the scan sees controllers at all; production has none yet.
    assertThat(controllers).isNotEmpty();
    List<String> violations = new ArrayList<>();
    for (Class<?> controller : controllers) {
      violations.addAll(violations(controller));
    }
    assertThat(violations).isEmpty();
  }

  @Test
  @Tag("AC-S1-F01-003-01")
  void theCheckRejectsAMissingPrefixAndAVersionSegment() {
    assertThat(violations(Unprefixed.class)).hasSize(1);
    assertThat(violations(Versioned.class)).hasSize(1);
    assertThat(violations(MethodOnly.class)).isEmpty();
  }

  /** Every combined class-and-method path of {@code controller} that breaks the convention. */
  static List<String> violations(Class<?> controller) {
    List<String> prefixes = paths(controller);
    if (prefixes.isEmpty()) {
      prefixes = List.of("");
    }
    List<String> violations = new ArrayList<>();
    for (Method method : controller.getDeclaredMethods()) {
      if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
        continue;
      }
      List<String> suffixes = paths(method);
      if (suffixes.isEmpty()) {
        suffixes = List.of("");
      }
      for (String prefix : prefixes) {
        for (String suffix : suffixes) {
          String path = join(prefix, suffix);
          if (!path.startsWith("/api/") || VERSION_SEGMENT.matcher(path).matches()) {
            violations.add(controller.getName() + "#" + method.getName() + " -> " + path);
          }
        }
      }
    }
    return violations;
  }

  private static List<String> paths(AnnotatedElement element) {
    RequestMapping mapping =
        AnnotatedElementUtils.findMergedAnnotation(element, RequestMapping.class);
    if (mapping == null) {
      return List.of();
    }
    List<String> paths = new ArrayList<>(List.of(mapping.path()));
    return paths;
  }

  private static String join(String prefix, String suffix) {
    if (suffix.isEmpty()) {
      return prefix;
    }
    if (prefix.endsWith("/") || suffix.startsWith("/")) {
      return prefix + suffix;
    }
    return prefix + "/" + suffix;
  }

  private static List<Class<?>> controllers() throws ClassNotFoundException {
    ClassPathScanningCandidateComponentProvider scanner =
        new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
    List<Class<?>> classes = new ArrayList<>();
    for (BeanDefinition candidate : scanner.findCandidateComponents("vn.edu.hust")) {
      classes.add(ClassUtils.forName(candidate.getBeanClassName(), null));
    }
    return classes;
  }

  // Deliberate violations for the self-test. Not @Controller, so the scan above never sees them.

  @RequestMapping("/fixtures")
  static class Unprefixed {
    @GetMapping("/x")
    void x() {}
  }

  @RequestMapping("/api/v1/fixtures")
  static class Versioned {
    @GetMapping
    void x() {}
  }

  static class MethodOnly {
    @GetMapping("/api/fixtures/y")
    void y() {}
  }
}
