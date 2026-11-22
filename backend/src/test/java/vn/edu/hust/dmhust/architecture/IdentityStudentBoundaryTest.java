package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Boundaries between the identity and student modules (task T009, research B6). Each rule runs on
 * the production classes and must fail on the deliberately wrong classes in {@code
 * vn.edu.hust.boundaryfixture}.
 */
class IdentityStudentBoundaryTest {

  static final String PRODUCTION = "vn.edu.hust.dmhust";
  static final String FIXTURE = "vn.edu.hust.boundaryfixture";

  private static JavaClasses production;
  private static JavaClasses fixtures;

  @BeforeAll
  static void importClasses() {
    production =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(PRODUCTION);
    fixtures = new ClassFileImporter().importPackages(FIXTURE);
  }

  static ArchRule identityNeverUsesStudent(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.identity..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + ".modules.student..")
        .as("identity never depends on student; student enforces its gate through identity's SPI");
  }

  static ArchRule studentUsesIdentityOnlyThroughItsApi(String root) {
    DescribedPredicate<JavaClass> identityInternals =
        resideInAPackage(root + ".modules.identity..")
            .and(not(resideInAPackage(root + ".modules.identity.contract..")))
            .as("identity classes outside ..identity.contract..");
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.student..")
        .should()
        .dependOnClassesThat(identityInternals)
        .as("student uses identity only through ..modules.identity.contract..");
  }

  static ArchRule identityAndStudentDomainsAreFrameworkFree(String root) {
    return noClasses()
        .that()
        .resideInAnyPackage(root + ".modules.identity.domain..", root + ".modules.student.domain..")
        .and()
        .resideOutsideOfPackage(root + ".modules.identity.domain.entity..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "org.springframework..",
            "jakarta.persistence..",
            "jakarta.servlet..",
            "org.hibernate..")
        .as("identity and student domains have no Spring, JPA or servlet dependency");
  }

  @Test
  void theProductionScanSeesTheIdentityDomain() {
    assertThat(production.contain(PRODUCTION + ".modules.identity.domain.PasswordPolicy")).isTrue();
    assertThat(fixtures.contain(FIXTURE + ".modules.identity.application.UsesStudent")).isTrue();
  }

  @Test
  void productionIdentityNeverUsesStudent() {
    identityNeverUsesStudent(PRODUCTION).check(production);
  }

  @Test
  void identityUsingStudentFailsEvenThroughStudentsApi() {
    List<String> details = violations(identityNeverUsesStudent(FIXTURE));
    assertThat(details).isNotEmpty().allMatch(d -> d.contains("identity.application.UsesStudent"));
  }

  @Test
  void productionStudentUsesIdentityOnlyThroughItsApi() {
    studentUsesIdentityOnlyThroughItsApi(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  void studentUsingIdentityInternalsFails() {
    List<String> details = violations(studentUsesIdentityOnlyThroughItsApi(FIXTURE));
    assertThat(details)
        .isNotEmpty()
        .allMatch(d -> d.contains("UsesIdentityInternal"))
        .noneMatch(d -> d.contains("UsesIdentityApi"));
  }

  @Test
  void productionDomainsAreFrameworkFree() {
    identityAndStudentDomainsAreFrameworkFree(PRODUCTION).check(production);
  }

  @Test
  void aFrameworkTypeInEitherDomainFails() {
    List<String> details = violations(identityAndStudentDomainsAreFrameworkFree(FIXTURE));
    assertThat(details)
        .anyMatch(d -> d.contains("JpaInIdentityDomain") && d.contains("jakarta.persistence"))
        .anyMatch(d -> d.contains("ServletInStudentDomain") && d.contains("jakarta.servlet"))
        .noneMatch(d -> d.contains("PureStudentDomain"));
  }

  private static List<String> violations(ArchRule rule) {
    EvaluationResult result = rule.evaluate(fixtures);
    assertThat(result.hasViolation()).as(rule.getDescription()).isTrue();
    return result.getFailureReport().getDetails();
  }
}
