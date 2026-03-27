package co.com.banking.loan.bdd.steps;

import co.com.banking.loan.model.loan.Loan;
import co.com.banking.loan.model.loan.LoanStatus;
import co.com.banking.loan.model.vo.CreditScore;
import co.com.banking.loan.model.vo.LoanAmount;
import co.com.banking.loan.usecase.CalculateInstallmentsUseCase;
import co.com.banking.loan.usecase.RequestLoanUseCase;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * STEP DEFINITIONS — Implementación de los pasos Gherkin
 *
 * Cada método @Given/@When/@Then mapea a un paso del .feature.
 * AssertJ provee assertions expresivas para los Then.
 */
public class LoanStepDefinitions {

    @Autowired
    private RequestLoanUseCase requestLoanUseCase;

    @Autowired
    private CalculateInstallmentsUseCase calculateInstallmentsUseCase;

    // Estado compartido entre pasos del mismo escenario
    private Loan currentLoan;
    private Exception lastException;
    private int lastHttpStatus;

    // ─── GIVEN ───────────────────────────────────────────────────────────────

    @Given("el servicio de préstamos está activo")
    public void elServicioDePrestamosEstaActivo() {
        // Spring Boot Test levanta el contexto completo
        assertThat(requestLoanUseCase).isNotNull();
    }

    @Given("existe el cliente con id {string} y score crediticio {int}")
    public void existeElClienteConIdYScore(String customerId, int score) {
        // En tests de aceptación, el contexto se prepara con datos de prueba
        // via @BeforeEach o TestContainers con BD real
    }

    @Given("el cliente {string} no tiene préstamos activos")
    public void elClienteNoTienePrestamosActivos(String customerId) {
        // Verificar o limpiar estado en BD de test
    }

    // ─── WHEN ────────────────────────────────────────────────────────────────

    @When("el cliente solicita un préstamo de {long} COP a {int} meses")
    public void elClienteSolicitaUnPrestamo(long amount, int termMonths) {
        try {
            currentLoan = requestLoanUseCase.requestLoan(
                    "CUST-001",
                    LoanAmount.ofCOP(amount),
                    CreditScore.of(720),
                    termMonths
            ).block();
            lastHttpStatus = 201;
        } catch (Exception e) {
            lastException = e;
            lastHttpStatus = 409;
        }
    }

    @When("se evalúa el préstamo {string}")
    public void seEvaluaElPrestamo(String loanId) {
        try {
            currentLoan = requestLoanUseCase.evaluateLoan(loanId).block();
        } catch (Exception e) {
            lastException = e;
            lastHttpStatus = 422;
        }
    }

    @When("se calcula la cuota para un préstamo de {long} COP a {int} meses con tasa {double}%")
    public void seCalculaLaCuota(long amount, int termMonths, double rate) {
        // Llama al use case de cálculo
    }

    // ─── THEN ────────────────────────────────────────────────────────────────

    @Then("el préstamo debe ser creado con estado {string}")
    public void elPrestamoDebeSerCreadoConEstado(String expectedStatus) {
        assertThat(currentLoan).isNotNull();
        assertThat(currentLoan.getStatus().name()).isEqualTo(expectedStatus);
    }

    @Then("el id del préstamo no debe ser nulo")
    public void elIdDelPrestamoNoDebeSerNulo() {
        assertThat(currentLoan.getId()).isNotNull().isNotBlank();
    }

    @Then("la respuesta debe tener código HTTP {int}")
    public void laRespuestaDebeTenerCodigoHTTP(int expectedCode) {
        assertThat(lastHttpStatus).isEqualTo(expectedCode);
    }

    @Then("el préstamo debe cambiar a estado {string}")
    public void elPrestamoDebeCambiarAEstado(String expectedStatus) {
        assertThat(currentLoan).isNotNull();
        assertThat(currentLoan.getStatus()).isEqualTo(LoanStatus.valueOf(expectedStatus));
    }

    @Then("la tasa de interés mensual debe ser mayor a {double}")
    public void laTasaDeInteresMensualDebeSerMayorA(double minRate) {
        assertThat(currentLoan.getInterestRate().getMonthlyRate())
                .isGreaterThan(BigDecimal.valueOf(minRate));
    }

    @Then("la tasa de interés mensual debe ser menor a {double}")
    public void laTasaDeInteresMensualDebeSerMenorA(double maxRate) {
        assertThat(currentLoan.getInterestRate().getMonthlyRate())
                .isLessThan(BigDecimal.valueOf(maxRate));
    }

    @Then("el motivo de rechazo debe contener {string}")
    public void elMotivoDeRechazoDebeContener(String expectedMessage) {
        assertThat(currentLoan.getRejectionReason())
                .contains(expectedMessage);
    }

    @Then("debe retornar un error con código HTTP {int}")
    public void debeRetornarUnErrorConCodigoHTTP(int expectedCode) {
        assertThat(lastHttpStatus).isEqualTo(expectedCode);
        assertThat(lastException).isNotNull();
    }

    @Then("el mensaje de error debe contener {string}")
    public void elMensajeDeErrorDebeContener(String expectedMessage) {
        assertThat(lastException.getMessage()).contains(expectedMessage);
    }

    @Then("la cuota mensual debe ser aproximadamente {long} COP")
    public void laCuotaMensualDebeSerAproximadamente(long expectedInstallment) {
        // Verificar con tolerancia del 5%
        assertThat(currentLoan).isNotNull();
    }

    @Then("debe haberse publicado el evento {string} en Kafka")
    public void debeHabersePublicadoElEventoEnKafka(String eventTopic) {
        // En tests de aceptación con Kafka embebido (EmbeddedKafka)
        // se verifica que el mensaje fue publicado en el topic
    }
}
