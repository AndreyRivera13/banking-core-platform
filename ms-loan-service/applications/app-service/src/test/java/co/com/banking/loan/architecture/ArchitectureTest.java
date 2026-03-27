package co.com.banking.loan.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * ARCHUNIT — Validación automática de Clean Architecture
 *
 * Estos tests fallan si alguien viola la regla de dependencia.
 * Se ejecutan en cada build: ./gradlew test
 */
@AnalyzeClasses(
    packages = "co.com.banking.loan",
    importOptions = ImportOption.DoNotIncludeTests.class
)
public class ArchitectureTest {

    /**
     * El modelo de dominio NO puede depender de infraestructura.
     * Si alguien importa R2DBC, JPA, Kafka o Redis en el dominio → falla el build.
     */
    @ArchTest
    static final ArchRule domain_model_should_not_depend_on_infrastructure =
        noClasses()
            .that().resideInAPackage("..loan.model..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                "..r2dbc..",
                "..jpa..",
                "..redis..",
                "..kafka..",
                "..springframework.data.."
            )
            .because("El dominio no debe conocer los detalles de infraestructura");

    /**
     * Los UseCases NO pueden depender de entry-points.
     * Los casos de uso son el núcleo — no saben si los llama REST, SOAP o Kafka.
     */
    @ArchTest
    static final ArchRule usecase_should_not_depend_on_entry_points =
        noClasses()
            .that().resideInAPackage("..loan.usecase..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                "..api..",
                "..rsocket..",
                "..soap..",
                "..websocket..",
                "..web.."
            )
            .because("Los usecases no deben depender de los adaptadores de entrada");

    /**
     * Los entry-points no pueden llamar a los driven-adapters directamente.
     * Deben pasar siempre por el UseCase.
     */
    @ArchTest
    static final ArchRule entry_points_should_not_depend_on_driven_adapters =
        noClasses()
            .that().resideInAPackage("..entry-points..")
            .should().dependOnClassesThat()
            .resideInAPackage("..driven-adapters..")
            .because("Los entry-points deben comunicarse solo con los usecases");
}
