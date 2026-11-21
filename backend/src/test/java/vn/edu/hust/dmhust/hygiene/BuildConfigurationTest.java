package vn.edu.hust.dmhust.hygiene;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

/** Guards the build configuration behind AC-S1-F01-001-01. */
class BuildConfigurationTest {

  private static Document pom() throws Exception {
    return DocumentBuilderFactory.newInstance()
        .newDocumentBuilder()
        .parse(Path.of("pom.xml").toFile());
  }

  private static String text(Document doc, String xpath) throws Exception {
    return (String)
        XPathFactory.newInstance().newXPath().evaluate(xpath, doc, XPathConstants.STRING);
  }

  @Test
  @Tag("AC-S1-F01-001-01")
  void spotlessCheckRunsAtValidate() throws Exception {
    Document doc = pom();
    String base = "//plugin[artifactId='spotless-maven-plugin']/executions/execution";
    assertThat(text(doc, base + "/phase")).isEqualTo("validate");
    assertThat(text(doc, base + "/goals/goal")).isEqualTo("check");
  }

  @Test
  @Tag("AC-S1-F01-001-01")
  void unitAndIntegrationRunnersFailWhenNoTestRuns() throws Exception {
    Document doc = pom();
    assertThat(
            text(doc, "//plugin[artifactId='maven-surefire-plugin']/configuration/failIfNoTests"))
        .isEqualTo("true");
    assertThat(
            text(doc, "//plugin[artifactId='maven-failsafe-plugin']/configuration/failIfNoTests"))
        .isEqualTo("true");
  }

  @Test
  @Tag("AC-S1-F01-001-01")
  void compilesForJava21() throws Exception {
    assertThat(text(pom(), "/project/properties/java.version")).isEqualTo("21");
  }
}
