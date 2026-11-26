package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
    packages = "vn.edu.hust.dmhust",
    importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleLayersTest {
  @ArchTest
  static final ArchRule applicationUsesContracts =
      noClasses()
          .that()
          .resideInAPackage("..modules.*.application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..modules.*.infrastructure..",
              "..modules.*.api..",
              "..platform.web..",
              "jakarta.servlet..",
              "jakarta.persistence..",
              "org.springframework.jdbc..",
              "org.springframework.data.repository..",
              "org.springframework.data.jpa..",
              "org.springframework.data.jdbc..",
              "org.hibernate..",
              "org.springframework.http..",
              "org.springframework.web..");

  @ArchTest
  static final ArchRule domainStaysInside =
      noClasses()
          .that()
          .resideInAPackage("..modules.*.domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..modules.*.application..",
              "..modules.*.infrastructure..",
              "..modules.*.api..",
              "..platform.web..",
              "org.springframework..",
              "jakarta.servlet..");

  @ArchTest
  static final ArchRule identityApiDoesNotDependOnInfrastructure =
      noClasses()
          .that()
          .resideInAPackage("..modules.identity.api..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..modules.*.infrastructure..");

  @ArchTest
  static final ArchRule publishedContractsStayIndependent =
      noClasses()
          .that()
          .resideInAPackage("..modules.*.contract..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..modules.*.application..",
              "..modules.*.infrastructure..",
              "..modules.*.api..",
              "..modules.*.domain.entity..",
              "jakarta.persistence..",
              "jakarta.servlet..");
}
