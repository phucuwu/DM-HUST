package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * S1-F03 T007: inside the application, the student module depends only on itself, on {@code
 * ..modules.identity.contract..} and on {@code ..platform..} (Constitution IV; research R2). The
 * rule runs on the production classes and must reject the deliberately wrong fixture in {@code
 * vn.edu.hust.boundaryfixture.modules.student}.
 */
class StudentModuleBoundaryTest {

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

  static ArchRule studentDependsOnNoOtherApplicationPackage(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.student..")
        .should()
        .dependOnClassesThat(
            resideInAPackage(root + "..")
                .and(
                    not(
                        resideInAnyPackage(
                            root + ".modules.student..",
                            root + ".modules.identity.contract..",
                            root + ".platform.."))))
        .as("student depends only on student, identity.contract and platform");
  }

  @Test
  void theScanSeesTheStudentModuleAndTheFixture() {
    assertThat(
            production.contain(
                PRODUCTION + ".modules.student.application.profile.command.CorrectProfileHandler"))
        .isTrue();
    assertThat(fixtures.contain(FIXTURE + ".modules.student.application.UsesOtherModule")).isTrue();
  }

  @Test
  void productionStudentStaysWithinItsBoundary() {
    studentDependsOnNoOtherApplicationPackage(PRODUCTION).check(production);
  }

  @Test
  void theRuleRejectsAStudentClassUsingAnotherModule() {
    assertThatThrownBy(() -> studentDependsOnNoOtherApplicationPackage(FIXTURE).check(fixtures))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("UsesOtherModule")
        .hasMessageContaining("UsesIdentityInternal");
  }
}
