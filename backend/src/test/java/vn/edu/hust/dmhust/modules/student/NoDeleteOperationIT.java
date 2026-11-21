package vn.edu.hust.dmhust.modules.student;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Repository;
import org.springframework.test.context.ActiveProfiles;

/**
 * S1-F03 T035: no operation permanently deletes an account or a student profile (BR-AUTH-68).
 * Archive is a deactivation and has no DELETE form; no repository or statement class of identity or
 * student declares a delete.
 */
@ActiveProfiles("local")
class NoDeleteOperationIT extends StudentApiIT {

  private static final String PACKAGE = "vn.edu.hust.dmhust.modules.";

  @Test
  @Tag("AC-S1-F03-004-06")
  @Tag("BR-AUTH-68")
  void theApiHasNoDeleteForStudentsOrAccounts() throws Exception {
    JsonNode doc =
        json.readTree(
            mvc.perform(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/v3/api-docs"))
                .andReturn()
                .getResponse()
                .getContentAsString());
    List<String> deletes = new ArrayList<>();
    doc.get("paths")
        .properties()
        .forEach(path -> {
          if (path.getValue().has("delete")) {
            deletes.add(path.getKey());
          }
        });
    assertThat(doc.get("paths").has("/api/admin/accounts/{accountId}/deactivate")).isTrue();
    assertThat(deletes)
        .noneMatch(p -> p.startsWith("/api/students"))
        .noneMatch(p -> p.startsWith("/api/admin/accounts"))
        .noneMatch(p -> p.startsWith("/api/admin/students"))
        .noneMatch(p -> p.startsWith("/api/me"));
  }

  @Test
  @Tag("AC-S1-F03-004-06")
  @Tag("BR-AUTH-68")
  void noRepositoryDeclaresADeleteOfAccountsOrProfiles() throws Exception {
    List<String> found = new ArrayList<>();
    for (String module : List.of("identity", "student")) {
      Path root = Path.of("src/main/java/vn/edu/hust/dmhust/modules", module);
      for (Path file : javaFiles(root)) {
        String name = file.toString().replace('\\', '/');
        String className =
            PACKAGE
                + name.substring(name.indexOf("modules/") + "modules/".length(), name.length() - 5)
                    .replace('/', '.');
        Class<?> type = Class.forName(className);
        boolean repository =
            type.isAnnotationPresent(Repository.class)
                || org.springframework.data.repository.Repository.class.isAssignableFrom(type);
        if (!repository) {
          continue;
        }
        for (Method method : type.getDeclaredMethods()) {
          if (method.getName().toLowerCase(Locale.ROOT).startsWith("delete")) {
            found.add(type.getSimpleName() + "#" + method.getName());
          }
        }
        String source = Files.readString(file).toLowerCase(Locale.ROOT);
        for (String table : List.of("user_account", "student", "profile_correction_request")) {
          if (source.contains("delete from " + table)) {
            found.add(type.getSimpleName() + " deletes from " + table);
          }
        }
      }
    }
    assertThat(found).isEmpty();
  }

  private static List<Path> javaFiles(Path root) throws IOException {
    try (Stream<Path> files = Files.walk(root)) {
      return files
          .filter(p -> p.toString().endsWith(".java"))
          .filter(p -> !p.getFileName().toString().equals("package-info.java"))
          .toList();
    }
  }
}
