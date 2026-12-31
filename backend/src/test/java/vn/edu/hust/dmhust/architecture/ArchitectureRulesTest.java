package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.EvaluationResult;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.Filters;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeletableEntity;
import vn.edu.hust.dmhust.platform.persistence.softdelete.SoftDeleteRepository;

/**
 * The module-boundary rules (research R7). Each rule is a function of a root package, and has two
 * tests:
 *
 * <ol>
 *   <li>against the production classes of {@code vn.edu.hust.dmhust}, allowing an empty selection
 *       while no business module exists yet;
 *   <li>against the deliberately violating fixtures in {@code vn.edu.hust.archfixture}, asserting
 *       that the rule <b>fails</b> and names the offending class. This is what stops a rule from
 *       passing vacuously.
 * </ol>
 */
class ArchitectureRulesTest {

  static final String PRODUCTION = "vn.edu.hust.dmhust";
  static final String FIXTURE = "vn.edu.hust.archfixture";

  /** Never let a fixture class reach a production scan, whatever the classpath (T045). */
  static final ImportOption EXCLUDE_ARCH_FIXTURES =
      location -> !location.contains("/vn/edu/hust/archfixture/");

  private static JavaClasses production;
  private static JavaClasses fixtures;

  @BeforeAll
  static void importClasses() {
    production =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(EXCLUDE_ARCH_FIXTURES)
            .importPackages(PRODUCTION);
    fixtures = new ClassFileImporter().importPackages(FIXTURE);
  }

  @Test
  void theProductionScanSeesProductionClassesOnly() {
    assertThat(production.contain("vn.edu.hust.dmhust.DmsApplication")).isTrue();
    assertThat(production.stream().map(JavaClass::getName))
        .noneMatch(name -> name.startsWith(FIXTURE))
        .noneMatch(name -> name.endsWith("Test") || name.endsWith("IT"));
    assertThat(fixtures.contain(FIXTURE + ".modules.alpha.application.UsesBetaInternal")).isTrue();
  }

  // AC-S1-F01-002-01 ------------------------------------------------------------------------------

  static ArchRule modulesMeetOnlyThroughTheirApi(String root) {
    return classes()
        .that()
        .resideInAPackage(root + ".modules..")
        .should(useOtherModulesOnlyThroughTheirApi(root))
        .as("modules use each other only through ..modules.<name>.contract..");
  }

  @Test
  @Tag("AC-S1-F01-002-01")
  void productionModulesMeetOnlyThroughTheirApi() {
    modulesMeetOnlyThroughTheirApi(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S1-F01-002-01")
  void usingAnotherModulesInternalPackageFails() {
    EvaluationResult result = modulesMeetOnlyThroughTheirApi(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .allMatch(d -> d.contains("UsesBetaInternal"))
        .anyMatch(d -> d.contains("BetaInternal"));
    assertThat(details(result)).noneMatch(d -> d.contains("UsesBetaApi"));
  }

  // AC-S1-F01-002-02 ------------------------------------------------------------------------------

  static ArchRule platformNeverUsesModules(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".platform..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + ".modules..")
        .as("platform never depends on a business module");
  }

  @Test
  @Tag("AC-S1-F01-002-02")
  void productionPlatformNeverUsesModules() {
    // The platform package is not empty, so this rule is never vacuous in production.
    assertThat(production.stream().map(JavaClass::getPackageName))
        .anyMatch(p -> p.startsWith(PRODUCTION + ".platform"));
    platformNeverUsesModules(PRODUCTION).check(production);
  }

  @Test
  @Tag("AC-S1-F01-002-02")
  void platformUsingAModuleFails() {
    EvaluationResult result = platformNeverUsesModules(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result)).isNotEmpty().allMatch(d -> d.contains("platform.UsesModule"));
  }

  // AC-S1-F01-002-03 ------------------------------------------------------------------------------

  static ArchRule modulesAreFreeOfCycles(String root) {
    return slices()
        .matching(root + ".modules.(*)..")
        .namingSlices("module $1")
        .should()
        .beFreeOfCycles()
        .as("modules are free of dependency cycles");
  }

  @Test
  @Tag("AC-S1-F01-002-03")
  void productionModulesAreFreeOfCycles() {
    modulesAreFreeOfCycles(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S1-F01-002-03")
  void aCycleBetweenModulesFailsAndIsNamed() {
    EvaluationResult result = modulesAreFreeOfCycles(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    String report = result.getFailureReport().toString();
    assertThat(report).contains("Cycle detected").contains("module gamma").contains("module delta");
    // Alpha uses beta one way only: not a cycle.
    assertThat(report).doesNotContain("module alpha").doesNotContain("module beta");
  }

  // AC-S1-F01-002-04 ------------------------------------------------------------------------------

  static ArchRule domainIsFreeOfFrameworks(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + "..domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "org.springframework..",
            "jakarta.persistence..",
            "jakarta.servlet..",
            "org.hibernate..")
        .as("domain classes depend on no Spring, HTTP or persistence type");
  }

  @Test
  @Tag("AC-S1-F01-002-04")
  void productionDomainIsFreeOfFrameworks() {
    domainIsFreeOfFrameworks(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S1-F01-002-04")
  void aFrameworkTypeInTheDomainFails() {
    EvaluationResult result = domainIsFreeOfFrameworks(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .isNotEmpty()
        .allMatch(d -> d.contains("SpringInDomain"))
        .anyMatch(d -> d.contains("org.springframework.stereotype.Component"));
  }

  // AC-S1-F01-002-05 ------------------------------------------------------------------------------

  static ArchRule webExposesNoEntity(String root) {
    return methods()
        .that()
        .areDeclaredInClassesThat()
        .resideInAnyPackage(root + "..infrastructure.web..", root + ".modules.*.api..")
        .and()
        .arePublic()
        .should(notExposeAnEntity())
        .as("public web-layer methods never take or return an @Entity type");
  }

  @Test
  @Tag("AC-S1-F01-002-05")
  void productionWebExposesNoEntity() {
    webExposesNoEntity(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S1-F01-002-05")
  void anEntityInAWebSignatureFails() {
    EvaluationResult result = webExposesNoEntity(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    List<String> details = details(result);
    assertThat(details).hasSize(3);
    assertThat(details)
        .anyMatch(d -> d.contains("returnsEntity()"))
        .anyMatch(d -> d.contains("takesEntity("))
        .anyMatch(d -> d.contains("returnsEntityInList()"))
        .noneMatch(d -> d.contains("internalHelper") || d.contains("returnsView"));
  }

  // AC-S1-F01-004-03 ------------------------------------------------------------------------------

  static final String TEST_FIXTURES = "vn.edu.hust.fixtures";

  static ArchRule softDeletableEntitiesCarryTheFilter(String root) {
    return classes()
        .that()
        .resideInAPackage(root + "..")
        .and()
        .areAssignableTo(SoftDeletableEntity.class)
        .and()
        .doNotHaveFullyQualifiedName(SoftDeletableEntity.class.getName())
        .should(carryTheSoftDeleteFilter())
        .as("every SoftDeletableEntity subclass carries @Filter(name = \"softDelete\")");
  }

  static ArchRule softDeletableRepositoriesCannotHardDelete(String root) {
    return classes()
        .that()
        .resideInAPackage(root + "..")
        .and()
        .areAssignableTo(Repository.class)
        .and()
        .doNotHaveFullyQualifiedName(SoftDeleteRepository.class.getName())
        .should(notHardDeleteASoftDeletableEntity())
        .as(
            "repositories managing a soft-deletable entity extend SoftDeleteRepository and cannot"
                + " hard delete");
  }

  @Test
  @Tag("AC-S1-F01-004-03")
  void productionSoftDeletableEntitiesCarryTheFilter() {
    softDeletableEntitiesCarryTheFilter(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S1-F01-004-03")
  void productionSoftDeletableRepositoriesCannotHardDelete() {
    softDeletableRepositoriesCannotHardDelete(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S1-F01-004-03")
  void theCorrectTestFixturePassesBothSoftDeleteRules() {
    JavaClasses testFixtures = new ClassFileImporter().importPackages(TEST_FIXTURES);
    assertThat(testFixtures.contain(TEST_FIXTURES + ".ArchiveItem")).isTrue();
    softDeletableEntitiesCarryTheFilter(TEST_FIXTURES).check(testFixtures);
    softDeletableRepositoriesCannotHardDelete(TEST_FIXTURES).check(testFixtures);
  }

  @Test
  @Tag("AC-S1-F01-004-03")
  void aSoftDeletableEntityWithoutTheFilterFails() {
    EvaluationResult result = softDeletableEntitiesCarryTheFilter(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .hasSize(1)
        .allMatch(d -> d.contains("UnfilteredItem"))
        .noneMatch(d -> d.contains("FilteredItem "));
  }

  @Test
  @Tag("AC-S1-F01-004-03")
  void aRepositoryThatCanHardDeleteFails() {
    EvaluationResult result = softDeletableRepositoriesCannotHardDelete(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    List<String> details = details(result);
    assertThat(details)
        .anyMatch(d -> d.contains("HardDeleteRepository") && d.contains("CrudRepository"))
        .anyMatch(d ->
            d.contains("HardDeleteRepository") && d.contains("must extend SoftDeleteRepository"))
        .anyMatch(d ->
            d.contains("PlainRepositoryWithoutSoftDeleteBase")
                && d.contains("must extend SoftDeleteRepository"))
        .anyMatch(d -> d.contains("DeclaresDeleteRepository") && d.contains("deleteByIdIn"))
        .noneMatch(d -> d.contains("AllowedRepository"));
  }

  // S1-F04 research R1, decision D-4
  // ---------------------------------------------------------------

  /**
   * Housing asks accommodation for reservations only through its own SPI ({@code
   * housing.contract.RoomReservationProbe}), which accommodation implements. A direct dependency,
   * even on accommodation's api, would close a cycle once Sprint 2 accommodation calls housing.
   */
  static ArchRule housingNeverUsesAccommodation(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.housing..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + ".modules.accommodation..")
        .as("housing never depends on accommodation");
  }

  @Test
  void productionHousingNeverUsesAccommodation() {
    housingNeverUsesAccommodation(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  void housingUsingAccommodationFails() {
    EvaluationResult result = housingNeverUsesAccommodation(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .isNotEmpty()
        .allMatch(d -> d.contains("UsesAccommodation"))
        .anyMatch(d -> d.contains("ReservationLookup"));
  }

  /**
   * S2-F14 T035 (dependency-contracts.md §1, "Forbidden edges"): accommodation feeds occupancy and
   * never reads it, so the two never form a cycle. Other modules reaching accommodation outside its
   * contract package is already refused by the module-contract rule above.
   */
  static ArchRule accommodationNeverUsesOccupancy(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.accommodation..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + ".modules.occupancy..")
        .as("accommodation never depends on occupancy");
  }

  @Test
  void productionAccommodationNeverUsesOccupancy() {
    accommodationNeverUsesOccupancy(PRODUCTION).check(production);
  }

  /**
   * S2-F14 T073 (C-06): other modules see housing's room lock only as its contract; the
   * implementation and its lock queries stay inside housing.
   */
  @Test
  void onlyHousingUsesTheRoomLockImplementation() {
    noClasses()
        .that()
        .resideOutsideOfPackage(PRODUCTION + ".modules.housing..")
        .should()
        .dependOnClassesThat()
        .haveSimpleNameStartingWith("RoomCapacityRead")
        .orShould()
        .dependOnClassesThat()
        .haveSimpleName("ReadRoomCapacityHandler")
        .check(production);
  }

  /** S2-F14 T073: accommodation reaches application, student and housing by contract only. */
  @Test
  void accommodationReachesItsProducersOnlyThroughTheirContracts() {
    noClasses()
        .that()
        .resideInAPackage(PRODUCTION + ".modules.accommodation..")
        .should()
        .dependOnClassesThat(
            JavaClass.Predicates.resideInAnyPackage(
                    PRODUCTION + ".modules.application..",
                    PRODUCTION + ".modules.student..",
                    PRODUCTION + ".modules.housing..")
                .and(
                    DescribedPredicate.not(
                        JavaClass.Predicates.resideInAPackage(
                            PRODUCTION + ".modules.*.contract..")))
                .as("application, student or housing internals"))
        .check(production);
  }

  // Issue #15 stricter boundary guards ------------------------------------------------------------

  static ArchRule infrastructureNeverUsesApiOrPlatformWeb(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.*.infrastructure..")
        .should()
        .dependOnClassesThat(
            resideInAnyPackage(root + ".modules.*.api..", root + ".platform.web..")
                .and(resideOutsideOfPackage(root + ".modules.identity.api.port..")))
        .as(
            "business infrastructure uses HTTP ports only, never controllers, DTOs or platform.web");
  }

  @Test
  void productionInfrastructureNeverUsesApiOrPlatformWeb() {
    infrastructureNeverUsesApiOrPlatformWeb(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  void infrastructureUsingApiOrPlatformWebFails() {
    EvaluationResult result = infrastructureNeverUsesApiOrPlatformWeb(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .anyMatch(d -> d.contains("InfraUsesApi") && d.contains("AlphaApiMarker"))
        .anyMatch(d -> d.contains("InfraUsesPlatformWeb") && d.contains("WebMarker"))
        .noneMatch(d -> d.contains("AlphaEntity") || d.contains("BetaInternal"));
  }

  static ArchRule domainNeverUsesContracts(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.*.domain..")
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + ".modules.*.contract..")
        .as("module domain never depends on module contract packages");
  }

  @Test
  void productionDomainNeverUsesContracts() {
    domainNeverUsesContracts(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  void domainUsingContractFails() {
    EvaluationResult result = domainNeverUsesContracts(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .isNotEmpty()
        .allMatch(d -> d.contains("DomainUsesContract"))
        .anyMatch(d -> d.contains("AlphaContractMarker"))
        .noneMatch(d -> d.contains("PureDomain"));
  }

  static ArchRule writeRepositoriesNeverUseApplicationOrReadProjections(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules.*.domain.repository.write..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            root + ".modules.*.application..",
            root + ".modules.*.domain.repository.read..",
            root + "..projection..",
            root + "..read..")
        .as("write repositories never depend on application or read projection packages");
  }

  @Test
  void productionWriteRepositoriesNeverUseApplicationOrReadProjections() {
    writeRepositoriesNeverUseApplicationOrReadProjections(PRODUCTION)
        .allowEmptyShould(true)
        .check(production);
  }

  @Test
  void writeRepositoryUsingApplicationOrReadProjectionFails() {
    EvaluationResult result =
        writeRepositoriesNeverUseApplicationOrReadProjections(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .anyMatch(d -> d.contains("WriteRepoUsesApplication") && d.contains("UsesBetaApi"))
        .anyMatch(
            d -> d.contains("WriteRepoUsesReadProjection") && d.contains("AlphaReadProjection"))
        .noneMatch(d -> d.contains("ValidWriteRepository"));
  }

  static ArchRule nonIdentityModulesNeverUseSecurityContextHolder(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + ".modules..")
        .and()
        .resideOutsideOfPackage(root + ".modules.identity..")
        .should()
        .dependOnClassesThat()
        .haveFullyQualifiedName("org.springframework.security.core.context.SecurityContextHolder")
        .as("business modules outside identity never use SecurityContextHolder directly");
  }

  @Test
  void productionNonIdentityModulesNeverUseSecurityContextHolder() {
    nonIdentityModulesNeverUseSecurityContextHolder(PRODUCTION)
        .allowEmptyShould(true)
        .check(production);
  }

  @Test
  void nonIdentityModuleUsingSecurityContextHolderFails() {
    EvaluationResult result =
        nonIdentityModulesNeverUseSecurityContextHolder(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .isNotEmpty()
        .allMatch(d -> d.contains("UsesSecurityContextHolder"))
        .noneMatch(d -> d.contains("IdentityUsesSecurityContextHolder"));
  }

  static ArchRule modulesUseClockOrBusinessCalendarOverSystemNow(String root) {
    return classes()
        .that()
        .resideInAPackage(root + ".modules..")
        .should(notCallNondeterministicNow())
        .as("business modules use injected Clock or BusinessCalendar instead of *.now()");
  }

  @Test
  void productionModulesUseClockOrBusinessCalendarOverSystemNow() {
    modulesUseClockOrBusinessCalendarOverSystemNow(PRODUCTION)
        .allowEmptyShould(true)
        .check(production);
  }

  @Test
  void nondeterministicNowInModuleFails() {
    EvaluationResult result =
        modulesUseClockOrBusinessCalendarOverSystemNow(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .anyMatch(d -> d.contains("UsesLocalDateNow") && d.contains("LocalDate.now()"))
        .anyMatch(d -> d.contains("UsesInstantNow") && d.contains("Instant.now()"))
        .noneMatch(d -> d.contains("UsesClockAndCalendar"));
  }

  // AC-S3-F19-003-04 ------------------------------------------------------------------------------

  static ArchRule modulesUseTheBusinessZone(String root) {
    return classes()
        .that()
        .resideInAPackage(root + ".modules..")
        .should(notCallZoneIdOf())
        .as("business modules take the zone from BusinessCalendar, never from ZoneId.of(...)");
  }

  @Test
  @Tag("AC-S3-F19-003-04")
  void productionModulesUseTheBusinessZone() {
    modulesUseTheBusinessZone(PRODUCTION).allowEmptyShould(true).check(production);
  }

  @Test
  @Tag("AC-S3-F19-003-04")
  void aLiteralZoneInAModuleFails() {
    EvaluationResult result = modulesUseTheBusinessZone(FIXTURE).evaluate(fixtures);

    assertThat(result.hasViolation()).isTrue();
    assertThat(details(result))
        .anyMatch(d -> d.contains("UsesLiteralZone") && d.contains("ZoneId.of"))
        .noneMatch(d -> d.contains("UsesClockAndCalendar"));
  }

  // Conditions ------------------------------------------------------------------------------------

  private static ArchCondition<JavaClass> useOtherModulesOnlyThroughTheirApi(String root) {
    Pattern module = Pattern.compile("^" + Pattern.quote(root) + "\\.modules\\.([^.]+)(\\..*)?$");
    return new ArchCondition<>("use other modules only through their contract package") {
      @Override
      public void check(JavaClass origin, ConditionEvents events) {
        Optional<String> own = moduleOf(module, origin.getPackageName());
        for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
          String targetPackage = dependency.getTargetClass().getPackageName();
          Matcher target = module.matcher(targetPackage);
          if (!target.matches() || own.map(target.group(1)::equals).orElse(false)) {
            continue;
          }
          String api = root + ".modules." + target.group(1) + ".contract";
          if (!targetPackage.equals(api) && !targetPackage.startsWith(api + ".")) {
            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
          }
        }
      }
    };
  }

  private static Optional<String> moduleOf(Pattern module, String packageName) {
    Matcher m = module.matcher(packageName);
    return m.matches() ? Optional.of(m.group(1)) : Optional.empty();
  }

  private static ArchCondition<JavaMethod> notExposeAnEntity() {
    return new ArchCondition<>("not take or return an @Entity type") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        Set<JavaClass> involved =
            new LinkedHashSet<>(method.getReturnType().getAllInvolvedRawTypes());
        method.getParameterTypes().forEach(p -> involved.addAll(p.getAllInvolvedRawTypes()));
        for (JavaClass type : involved) {
          if (type.isAnnotatedWith(Entity.class)) {
            events.add(
                SimpleConditionEvent.violated(
                    method, method.getFullName() + " exposes entity " + type.getName()));
          }
        }
      }
    };
  }

  private static ArchCondition<JavaClass> carryTheSoftDeleteFilter() {
    return new ArchCondition<>("carry @Filter(name = \"softDelete\")") {
      @Override
      public void check(JavaClass entity, ConditionEvents events) {
        List<Filter> filters = new ArrayList<>();
        entity.tryGetAnnotationOfType(Filter.class).ifPresent(filters::add);
        entity
            .tryGetAnnotationOfType(Filters.class)
            .ifPresent(container -> filters.addAll(List.of(container.value())));
        boolean filtered =
            filters.stream().anyMatch(f -> f.name().equals(SoftDeletableEntity.FILTER));
        if (!filtered) {
          events.add(
              SimpleConditionEvent.violated(
                  entity, entity.getName() + " has no @Filter(name = \"softDelete\")"));
        }
      }
    };
  }

  private static ArchCondition<JavaClass> notHardDeleteASoftDeletableEntity() {
    return new ArchCondition<>("not hard delete a soft-deletable entity") {
      @Override
      public void check(JavaClass repository, ConditionEvents events) {
        boolean softDeletable =
            managedTypes(repository).stream()
                .anyMatch(type -> type.isAssignableTo(SoftDeletableEntity.class));
        if (!softDeletable) {
          return;
        }
        if (!repository.isAssignableTo(SoftDeleteRepository.class)) {
          events.add(
              SimpleConditionEvent.violated(
                  repository,
                  repository.getName()
                      + " manages a SoftDeletableEntity and must extend SoftDeleteRepository"));
        }
        if (repository.isAssignableTo(CrudRepository.class)) {
          events.add(
              SimpleConditionEvent.violated(
                  repository,
                  repository.getName() + " extends CrudRepository, which can hard delete"));
        }
        for (JavaMethod method : repository.getAllMethods()) {
          String name = method.getName();
          if (name.startsWith("delete") || name.startsWith("remove")) {
            events.add(
                SimpleConditionEvent.violated(
                    method, repository.getName() + " exposes " + method.getFullName()));
          }
        }
      }
    };
  }

  /** The entity types a repository manages: the first type argument of its repository bases. */
  private static Set<JavaClass> managedTypes(JavaClass repository) {
    Set<JavaClass> types = new LinkedHashSet<>();
    for (JavaType base : repository.getInterfaces()) {
      if (base instanceof JavaParameterizedType parameterized
          && base.toErasure().isAssignableTo(Repository.class)
          && !parameterized.getActualTypeArguments().isEmpty()) {
        types.add(parameterized.getActualTypeArguments().get(0).toErasure());
      }
      types.addAll(managedTypes(base.toErasure()));
    }
    return types;
  }

  private static ArchCondition<JavaClass> notCallNondeterministicNow() {
    return new ArchCondition<>("not call nondeterministic java.time.*.now() without a Clock") {
      @Override
      public void check(JavaClass origin, ConditionEvents events) {
        for (JavaMethodCall call : origin.getMethodCallsFromSelf()) {
          if (!"now".equals(call.getTarget().getName())) {
            continue;
          }
          String ownerPackage = call.getTarget().getOwner().getPackageName();
          if (!"java.time".equals(ownerPackage)) {
            continue;
          }
          boolean takesClock =
              call.getTarget().getRawParameterTypes().stream()
                  .anyMatch(param -> Clock.class.getName().equals(param.getName()));
          if (!takesClock) {
            events.add(SimpleConditionEvent.violated(call, call.getDescription()));
          }
        }
      }
    };
  }

  private static ArchCondition<JavaClass> notCallZoneIdOf() {
    return new ArchCondition<>("not call java.time.ZoneId.of(...)") {
      @Override
      public void check(JavaClass origin, ConditionEvents events) {
        for (JavaMethodCall call : origin.getMethodCallsFromSelf()) {
          if ("of".equals(call.getTarget().getName())
              && "java.time.ZoneId".equals(call.getTarget().getOwner().getName())) {
            events.add(SimpleConditionEvent.violated(call, call.getDescription()));
          }
        }
      }
    };
  }

  private static List<String> details(EvaluationResult result) {
    return result.getFailureReport().getDetails();
  }
}
