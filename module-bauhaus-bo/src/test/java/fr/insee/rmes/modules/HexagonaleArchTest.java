package fr.insee.rmes.modules;

import static com.tngtech.archunit.core.domain.Dependency.Predicates.dependencyOrigin;
import static com.tngtech.archunit.core.domain.Dependency.Predicates.dependencyTarget;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.conditions.ArchConditions.onlyHaveDependenciesWhere;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.codeUnits;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import org.springframework.web.bind.annotation.*;

/**
 * Règles d'architecture hexagonale appliquées à l'ensemble de {@code fr.insee.rmes}.
 * <p>
 * Toutes les règles sont gelées ({@link FreezingArchRule}) : les violations héritées des modules
 * pas encore migrés sont enregistrées dans {@code archunit_store} et tolérées, mais toute nouvelle
 * violation fait échouer le build. Le store ne doit que décroître.
 * <p>
 * Attention : modifier la description d'une règle (packages autorisés, {@code because}...) crée une
 * nouvelle entrée dans le store sans supprimer l'ancienne. {@link ArchUnitStoreTest} détecte ces
 * entrées obsolètes ; il faut alors purger la ligne de {@code stored.rules} et son fichier de violations.
 */
@AnalyzeClasses(packages = "fr.insee.rmes", importOptions = ImportOption.DoNotIncludeTests.class)
public class HexagonaleArchTest {

    static final ArchRule DOMAIN_DEPENDENCIES = classes()
            .that()
            .resideInAPackage("..domain..")
            .should(onlyHaveDependenciesWhere(dependencyTarget(resideInAnyPackage(
                                    "..domain..",
                                    "java..",
                                    "org.apache.commons.lang3..",
                                    "org.jspecify.annotations..",
                                    "org.slf4j..",
                                    "fr.insee.rmes.modules.commons.hexagonal.."))
                            .or(dependencyOrigin(resideInAPackage("..domain.model.."))
                                    .and(dependencyTarget(resideInAPackage("com.fasterxml.jackson.annotation..")))))
                    .as("only depend on classes that reside in any package ['..domain..', 'java..',"
                            + " 'org.apache.commons.lang3..', 'org.jspecify.annotations..', 'org.slf4j..',"
                            + " 'fr.insee.rmes.modules.commons.hexagonal..'], or in 'com.fasterxml.jackson.annotation..'"
                            + " from '..domain.model..'"))
            .because("The domain should only depends of the domain");

    private static ArchCondition<JavaClass> beImplementedIn(String targetPackage, String prefix) {
        String description = prefix != null
                ? "be implemented in " + targetPackage + " package with prefix '" + prefix + "'"
                : "be implemented in " + targetPackage + " package";

        return new ArchCondition<JavaClass>(description) {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                var implementations = javaClass.getAllSubclasses().stream()
                        .filter(subClass -> {
                            String packageName = subClass.getPackage().getName();
                            // Check if package contains targetPackage or ends with it
                            return packageName.contains(targetPackage)
                                    || packageName.endsWith(targetPackage.replace(".", ""));
                        })
                        .toList();

                if (implementations.isEmpty()) {
                    String message = String.format(
                            "Port %s has no implementation in %s package", javaClass.getFullName(), targetPackage);
                    events.add(SimpleConditionEvent.violated(javaClass, message));
                    return;
                }

                // Check prefix if specified
                if (prefix != null) {
                    for (JavaClass implementation : implementations) {
                        if (!implementation.getSimpleName().startsWith(prefix)) {
                            String message = String.format(
                                    "Implementation %s does not start with prefix '%s'",
                                    implementation.getFullName(), prefix);
                            events.add(SimpleConditionEvent.violated(implementation, message));
                        }
                    }
                }
            }
        };
    }

    @ArchTest
    public static final ArchRule domainDependencies = FreezingArchRule.freeze(DOMAIN_DEPENDENCIES);

    @ArchTest
    public static final ArchRule webServiceNaming = FreezingArchRule.freeze(classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .haveSimpleNameEndingWith("Resources")
            .andShould()
            .resideInAPackage("..webservice.."));

    @ArchTest
    public static final ArchRule serverSideAdaptorShouldImplementServerSidePort = FreezingArchRule.freeze(classes()
            .that()
            .areAnnotatedWith(ServerSideAdaptor.class)
            .should()
            .resideInAPackage("..infrastructure..")
            .andShould()
            .implement(new DescribedPredicate<JavaClass>("Check if the interface is annotated with ServerSidePort") {
                @Override
                public boolean test(JavaClass javaClass) {
                    return javaClass.isAnnotatedWith(ServerSidePort.class);
                }
            }));

    @ArchTest
    public static final ArchRule webServicePackageDependendencies = FreezingArchRule.freeze(noClasses()
            .that()
            .resideInAPackage("..webservice..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..")
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(ServerSidePort.class)
            .because("The webservices should not depends of the serverside ports or the infrastructure "));

    @ArchTest
    public static final ArchRule infrastructurePackageDependendencies = FreezingArchRule.freeze(noClasses()
            .that()
            .resideInAPackage("..infrastructure..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..webservice..")
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(ClientSidePort.class)
            .because("The infrastructure should not depends of the clientside ports or the webservice "));

    @ArchTest
    public static final ArchRule clientsidePortsImplementedInDomain = FreezingArchRule.freeze(
            classes()
                    .that()
                    .areAnnotatedWith(ClientSidePort.class)
                    .should()
                    .resideInAPackage("..clientside..")
                    .andShould()
                    .beInterfaces()
                    .andShould()
                    .haveSimpleNameEndingWith("Service")
                    .andShould(beImplementedIn(".domain.", "Domain"))
                    .because(
                            "All clientside ports defined in domain should be implemented in domain package with 'Domain' prefix"));

    @ArchTest
    public static final ArchRule onlyClientSideInterfaceInsideClientSidePackage = FreezingArchRule.freeze(classes()
            .that()
            .resideInAPackage("..clientside..")
            .should()
            .beAnnotatedWith(ClientSidePort.class)
            .because("The package clientside should only contain Client Side port"));

    @ArchTest
    public static final ArchRule serversidePortsImplementedInInfrastructure = FreezingArchRule.freeze(classes()
            .that()
            .areAnnotatedWith(ServerSidePort.class)
            .should()
            .resideInAPackage("..serverside..")
            .andShould()
            .beInterfaces()
            .andShould(beImplementedIn(".infrastructure.", ""))
            .because("All serverside ports defined in domain should be implemented in infrastructure package"));

    @ArchTest
    public static final ArchRule onlyServerSidePortInsideServerSidePackage = FreezingArchRule.freeze(classes()
            .that()
            .resideInAPackage("..serverside..")
            .should()
            .beAnnotatedWith(ServerSidePort.class)
            .because("The package serverside should only contain Server Side port"));

    /**
     * Compteur de migration. Chaque contrôleur encore branché sur {@code bauhaus_services} (les
     * services historiques, hors architecture hexagonale) est une violation gelée ; le nombre
     * restant mesure ce qui reste à migrer et ne doit que décroître.
     */
    @ArchTest
    public static final ArchRule webServiceShouldNotDependOnLegacyServices = FreezingArchRule.freeze(noClasses()
            .that()
            .resideInAPackage("..webservice..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("fr.insee.rmes.modules.*.legacy.services..")
            .because("The webservices should depend on the domain ports, not on the legacy bauhaus_services"));

    // Port structure

    @ArchTest
    public static final ArchRule portsShouldBeInterfaces = FreezingArchRule.freeze(classes()
            .that()
            .resideInAPackage("..port..")
            .should()
            .beInterfaces()
            .because("All ports should be interfaces to define contracts"));

    @ArchTest
    public static final ArchRule domainShouldNotThrowRmesException = FreezingArchRule.freeze(codeUnits()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("fr.insee.rmes.modules..domain..")
            .should()
            .notDeclareThrowableOfType(assignableTo(RmesException.class))
            .because("The domain should expose unchecked domain exceptions, not the legacy checked RmesException"));
}
