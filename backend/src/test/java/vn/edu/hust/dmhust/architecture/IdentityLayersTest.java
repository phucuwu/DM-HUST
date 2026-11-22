package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
    packages = "vn.edu.hust.dmhust",
    importOptions = ImportOption.DoNotIncludeTests.class)
class IdentityLayersTest {
  @ArchTest
  static final ArchRule applicationUsesContracts =
      noClasses()
          .that()
          .resideInAPackage("..identity.application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..identity.infrastructure..",
              "..identity.api..",
              "..platform.web..",
              "jakarta.servlet..",
              "jakarta.persistence..",
              "org.springframework.jdbc..",
              "org.hibernate..",
              "org.springframework.http..",
              "org.springframework.web..");

  @ArchTest
  static final ArchRule domainStaysInside =
      noClasses()
          .that()
          .resideInAPackage("..identity.domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..identity.application..",
              "..identity.infrastructure..",
              "..identity.api..",
              "..platform.web..",
              "org.springframework..",
              "jakarta.servlet..");

  @ArchTest
  static final ArchRule publishedContractsStayIndependent =
      noClasses()
          .that()
          .resideInAPackage("..identity.contract..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "..identity.application..",
              "..identity.infrastructure..",
              "..identity.api..",
              "..identity.domain.entity..",
              "jakarta.persistence..",
              "jakarta.servlet..");
}
