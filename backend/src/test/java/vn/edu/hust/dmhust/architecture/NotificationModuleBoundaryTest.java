package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * S2-F17 T003: the notification module (2.08) depends only on itself, on {@code finance.contract},
 * {@code identity.contract} and platform; other modules reach it only through its {@code contract}
 * (constitution §IV; 2.05 record 01 L-7).
 */
class NotificationModuleBoundaryTest {

  private static final String ROOT = "vn.edu.hust.dmhust";
  private static JavaClasses production;

  @BeforeAll
  static void importClasses() {
    production =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);
  }

  @Test
  void notificationDependsOnlyOnItsAllowedPackages() {
    noClasses()
        .that()
        .resideInAPackage(ROOT + ".modules.notification..")
        .should()
        .dependOnClassesThat(
            resideInAPackage(ROOT + "..")
                .and(
                    not(
                        resideInAnyPackage(
                            ROOT + ".modules.notification..",
                            ROOT + ".modules.finance.contract..",
                            ROOT + ".modules.identity.contract..",
                            // the debt report's Student ID and name (record 34, AC 006-01)
                            ROOT + ".modules.student.contract..",
                            ROOT + ".platform.."))))
        .as(
            "notification depends only on notification, finance.contract, identity.contract,"
                + " student.contract, platform")
        .check(production);
  }

  @Test
  void otherModulesUseOnlyTheNotificationContract() {
    noClasses()
        .that()
        .resideInAPackage(ROOT + ".modules..")
        .and()
        .resideOutsideOfPackage(ROOT + ".modules.notification..")
        .should()
        .dependOnClassesThat(
            resideInAPackage(ROOT + ".modules.notification..")
                .and(not(resideInAPackage(ROOT + ".modules.notification.contract.."))))
        .as("other modules use only notification.contract")
        .check(production);
  }
}
