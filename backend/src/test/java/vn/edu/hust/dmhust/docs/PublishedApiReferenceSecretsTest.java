package vn.edu.hust.dmhust.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * AC-S3-F21-001-04: the published API reference holds no credential, token, key or real email
 * address. Examples may only use {@code example.*} domains.
 */
class PublishedApiReferenceSecretsTest {

  private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@([\\w-]+(\\.[\\w-]+)+)");
  private static final List<Pattern> SECRETS =
      List.of(
          Pattern.compile("eyJ[\\w-]{10,}\\.[\\w-]{10,}\\.[\\w-]{10,}"), // a JWT
          Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
          Pattern.compile("(?i)\"(password|secret|signingKey|token)\"\\s*:\\s*\"[^\"<]{6,}\""),
          Pattern.compile("[A-Za-z0-9+/]{43}=")); // a 256-bit Base64 key

  @Test
  @Tag("AC-S3-F21-001-04")
  void thePublishedReferenceHoldsNoSecretOrRealEmail() throws Exception {
    String doc = Files.readString(RepositoryDocs.resolve("docs/api/openapi.json"));
    for (Pattern secret : SECRETS) {
      assertThat(secret.matcher(doc).find()).as(secret.pattern()).isFalse();
    }
    Matcher email = EMAIL.matcher(doc);
    while (email.find()) {
      assertThat(email.group(1)).as(email.group()).matches("example\\.[a-z.]+");
    }
  }
}
