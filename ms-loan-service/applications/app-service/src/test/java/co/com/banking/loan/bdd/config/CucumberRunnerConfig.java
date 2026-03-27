package co.com.banking.loan.bdd.config;

import io.cucumber.junit.platform.engine.Constants;
import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * CUCUMBER BDD — Runner de pruebas de comportamiento
 *
 * Ejecutar con: ./gradlew test
 * Reporte HTML en: build/reports/cucumber/
 *
 * La anotación @Suite activa el motor de Cucumber en JUnit 5.
 * Los features se buscan en src/test/resources/features/
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(
    key   = Constants.GLUE_PROPERTY_NAME,
    value = "co.com.banking.loan.bdd"
)
@ConfigurationParameter(
    key   = Constants.PLUGIN_PROPERTY_NAME,
    value = "pretty, html:build/reports/cucumber/index.html, json:build/reports/cucumber/report.json"
)
@ConfigurationParameter(
    key   = Constants.FILTER_TAGS_PROPERTY_NAME,
    value = "not @Ignore"
)
public class CucumberRunnerConfig {
    // La configuración se hace solo con anotaciones
}
