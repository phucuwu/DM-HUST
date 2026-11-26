package vn.edu.hust.dmhust.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.edu.hust.dmhust.architecture.ArchitectureRulesTest.EXCLUDE_ARCH_FIXTURES;
import static vn.edu.hust.dmhust.architecture.ArchitectureRulesTest.FIXTURE;
import static vn.edu.hust.dmhust.architecture.ArchitectureRulesTest.PRODUCTION;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.RepositoryDefinition;
import org.springframework.web.bind.annotation.RestController;

class ResourceNamingRulesTest {

  // All business modules follow the per-resource layout; no temporary exceptions remain.
  private static final List<String> TEMPORARY_EXCEPTIONS = List.of();

  @Test
  void productionFollowsResourceNaming() {
    JavaClasses production =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(EXCLUDE_ARCH_FIXTURES)
            .importPackages(PRODUCTION + ".modules");
    List.of(
            controllerNames(PRODUCTION),
            repositoryNames(PRODUCTION),
            repositoryAdapters(PRODUCTION),
            jpaRepositories(PRODUCTION),
            resourceHandlers(PRODUCTION))
        .forEach(rule -> rule.check(production));
  }

  @Test
  void resourceNamingRulesRecognizeValidAndInvalidFixtures() {
    JavaClasses fixtures = new ClassFileImporter().importPackages(FIXTURE + ".modules.naming");

    assertViolations(fixtures, controllerNames(FIXTURE), "UnnamedEndpoint");
    assertViolations(fixtures, repositoryNames(FIXTURE), "ItemWriter", "ItemLookup");
    assertViolations(
        fixtures,
        repositoryAdapters(FIXTURE),
        "MisnamedAdapter",
        "MixedItemReadRepositoryAdapter",
        "MisplacedItemReadRepositoryAdapter",
        "MisplacedItemLookupAdapter");
    assertThat(repositoryAdapters(FIXTURE).evaluate(fixtures).getFailureReport().getDetails())
        .anyMatch(detail -> detail.contains("implements both read and write repositories"));
    assertViolations(fixtures, jpaRepositories(FIXTURE), "ItemStore", "MisplacedJpaRepository");
    assertViolations(fixtures, resourceHandlers(FIXTURE), "FindItemHandler", "ReadUnsafeHandler");
  }

  private static ArchRule controllerNames(String root) {
    return classes()
        .that(migratedModules(root))
        .and()
        .resideInAPackage(root + ".modules.*.api..")
        .and()
        .areAnnotatedWith(RestController.class)
        .should()
        .haveSimpleNameEndingWith("Controller");
  }

  private static ArchRule repositoryNames(String root) {
    var write = writeRepository(root);
    return classes()
        .that(migratedModules(root).and(write.or(rowReturningPort(root))))
        .should(
            new ArchCondition<>("use the read or write repository suffix") {
              @Override
              public void check(JavaClass type, ConditionEvents events) {
                String suffix = write.test(type) ? "WriteRepository" : "ReadRepository";
                if (!type.getSimpleName().endsWith(suffix)) {
                  events.add(
                      SimpleConditionEvent.violated(
                          type, type.getName() + " must end in " + suffix));
                }
              }
            });
  }

  private static ArchRule repositoryAdapters(String root) {
    var write = writeRepository(root);
    var read =
        readPort(root)
            .and(
                describe(
                    "have the ReadRepository suffix",
                    type -> type.getSimpleName().endsWith("ReadRepository")))
            .or(rowReturningPort(root));
    var adapterPackage = resideInAPackage(root + ".modules.*.infrastructure.persistence.adapter..");
    return classes()
        .that(migratedModules(root))
        .and()
        .areNotInterfaces()
        .should(
            new ArchCondition<>(
                "implement one kind of repository in persistence.adapter and use its name") {
              @Override
              public void check(JavaClass adapter, ConditionEvents events) {
                var interfaces = adapter.getAllRawInterfaces();
                boolean implementsRead = interfaces.stream().anyMatch(read);
                boolean implementsWrite = interfaces.stream().anyMatch(write);
                if (implementsRead && implementsWrite) {
                  events.add(
                      SimpleConditionEvent.violated(
                          adapter,
                          adapter.getName() + " implements both read and write repositories"));
                }
                for (JavaClass repository : interfaces) {
                  if (!read.test(repository) && !write.test(repository)) {
                    continue;
                  }
                  String suffix = repository.getSimpleName() + "Adapter";
                  if (!adapterPackage.test(adapter) || !adapter.getSimpleName().endsWith(suffix)) {
                    events.add(
                        SimpleConditionEvent.violated(
                            adapter,
                            adapter.getName()
                                + " implements "
                                + repository.getName()
                                + " and must live in infrastructure.persistence.adapter with a name ending in "
                                + suffix));
                  }
                }
              }
            });
  }

  private static ArchRule jpaRepositories(String root) {
    return classes()
        .that(migratedModules(root))
        .and()
        .areInterfaces()
        .and(
            describe(
                "are Spring Data repositories", ResourceNamingRulesTest::isSpringDataRepository))
        .should()
        .resideInAPackage(root + ".modules.*.infrastructure.persistence.jpa..")
        .andShould()
        .haveSimpleNameEndingWith("JpaRepository");
  }

  private static ArchRule resourceHandlers(String root) {
    var write = writeRepository(root);
    return classes()
        .that(migratedModules(root))
        .and()
        .resideInAPackage(root + ".modules.*.application.*..")
        .and()
        .resideOutsideOfPackage(root + ".modules.*.application.startup..")
        .and()
        .haveSimpleNameEndingWith("Handler")
        .should(
            new ArchCondition<>(
                "use Manage or Read handler names and keep read handlers read-only") {
              @Override
              public void check(JavaClass handler, ConditionEvents events) {
                String name = handler.getSimpleName();
                if (!name.matches("(Manage|Read).+Handler")) {
                  events.add(
                      SimpleConditionEvent.violated(
                          handler,
                          handler.getName() + " must be named Manage*Handler or Read*Handler"));
                }
                if (!name.startsWith("Read")) {
                  return;
                }
                for (Dependency dependency : handler.getDirectDependenciesFromSelf()) {
                  if (write.test(dependency.getTargetClass())) {
                    events.add(
                        SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                  }
                }
              }
            });
  }

  private static DescribedPredicate<JavaClass> migratedModules(String root) {
    if (TEMPORARY_EXCEPTIONS.isEmpty()) {
      return resideInAPackage(root + ".modules..");
    }
    String[] exceptions =
        TEMPORARY_EXCEPTIONS.stream()
            .map(module -> root + ".modules." + module + "..")
            .toArray(String[]::new);
    return resideInAPackage(root + ".modules..").and(not(resideInAnyPackage(exceptions)));
  }

  private static DescribedPredicate<JavaClass> writeRepository(String root) {
    return resideInAPackage(root + ".modules.*.domain.repository.write..")
        .and(describe("are interfaces", JavaClass::isInterface));
  }

  private static DescribedPredicate<JavaClass> readPort(String root) {
    return resideInAPackage(root + ".modules.*.application.port.read..")
        .and(describe("are interfaces", JavaClass::isInterface));
  }

  private static DescribedPredicate<JavaClass> rowReturningPort(String root) {
    return readPort(root)
        .and(
            describe(
                "return rows",
                type ->
                    type.getAllMethods().stream()
                        .flatMap(method -> method.getReturnType().getAllInvolvedRawTypes().stream())
                        .anyMatch(result -> result.getSimpleName().endsWith("Row"))));
  }

  private static boolean isSpringDataRepository(JavaClass type) {
    return type.isAssignableTo(Repository.class)
        || type.isAnnotatedWith(RepositoryDefinition.class);
  }

  private static void assertViolations(JavaClasses fixtures, ArchRule rule, String... offenders) {
    List<String> details = rule.evaluate(fixtures).getFailureReport().getDetails();
    assertThat(details).isNotEmpty();
    for (String offender : offenders) {
      assertThat(details).anyMatch(detail -> namesFixture(detail, offender));
    }
    assertThat(details)
        .allMatch(
            detail -> List.of(offenders).stream().anyMatch(name -> namesFixture(detail, name)));
  }

  private static boolean namesFixture(String detail, String name) {
    return detail.contains("$" + name + " ")
        || detail.contains("$" + name + ">")
        || detail.contains("$" + name + ".");
  }
}
