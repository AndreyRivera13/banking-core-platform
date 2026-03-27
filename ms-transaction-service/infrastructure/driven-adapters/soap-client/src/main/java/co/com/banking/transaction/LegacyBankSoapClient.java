package co.com.banking.transaction;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ws.client.core.support.WebServiceGatewaySupport;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;

/**
 * SOAP CLIENT — Driven Adapter
 *
 * ms-transaction-service actuando como CLIENTE SOAP
 * hacia bancos externos / sistemas ACH legacy.
 *
 * Casos de uso reales:
 *   - Confirmar transferencias ACH (Automated Clearing House)
 *   - Consultar estado de pagos en Redeban / Credibanco
 *   - Comunicarse con el Banco de la República
 *
 * WebServiceGatewaySupport provee:
 *   - Marshalling/Unmarshalling XML ↔ Java (JAXB)
 *   - Manejo de WS-Security headers
 *   - Timeout y retry configurables
 */
@Slf4j
public class LegacyBankSoapClient extends WebServiceGatewaySupport {

    private static final String ACH_WS_URL = "http://ach-legacy-bank:8090/ws";

    /**
     * Confirmar transferencia ACH con el banco externo.
     * Envuelto en Mono para integrarse con el modelo reactivo del sistema.
     */
    public Mono<AchConfirmationResponse> confirmAchTransfer(String transactionId,
                                                             BigDecimal amount,
                                                             String targetBankCode) {
        return Mono.fromCallable(() -> {
            // Construir request SOAP
            AchConfirmationRequest request = new AchConfirmationRequest();
            request.setTransactionId(transactionId);
            request.setAmount(amount);
            request.setTargetBankCode(targetBankCode);

            log.info("Enviando SOAP a banco ACH: txId={}, banco={}", transactionId, targetBankCode);

            // marshalSendAndReceive: serializa a XML, envía, deserializa respuesta
            AchConfirmationResponse response = (AchConfirmationResponse)
                    getWebServiceTemplate().marshalSendAndReceive(ACH_WS_URL, request);

            log.info("Respuesta SOAP ACH: txId={}, confirmado={}", transactionId, response.isConfirmed());
            return response;
        })
        .subscribeOn(Schedulers.boundedElastic()) // I/O bloqueante en pool dedicado
        .doOnError(e -> log.error("Error SOAP ACH: txId={}, error={}", transactionId, e.getMessage()));
    }

    /**
     * Consultar disponibilidad de fondos en banco externo.
     */
    public Mono<FundsAvailabilityResponse> checkFundsAvailability(String externalAccountId,
                                                                    BigDecimal requiredAmount) {
        return Mono.fromCallable(() -> {
            FundsAvailabilityRequest request = new FundsAvailabilityRequest();
            request.setAccountId(externalAccountId);
            request.setRequiredAmount(requiredAmount);

            return (FundsAvailabilityResponse)
                    getWebServiceTemplate().marshalSendAndReceive(ACH_WS_URL, request);
        })
        .subscribeOn(Schedulers.boundedElastic());
    }
}
