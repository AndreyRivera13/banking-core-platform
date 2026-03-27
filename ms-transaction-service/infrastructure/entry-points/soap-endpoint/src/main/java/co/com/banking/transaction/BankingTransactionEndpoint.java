package co.com.banking.transaction;

import co.com.banking.transaction.usecase.ExecuteTransferUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

/**
 * SOAP ENDPOINT — Entry Point (Driving Adapter)
 *
 * Expone operaciones bancarias para sistemas legacy que usan WS-SOAP.
 * Ejemplo real: bancos corresponsales, cámaras de compensación ACH,
 * sistemas core bancario legacy (Finacle, Temenos, FIS).
 *
 * URL: POST http://localhost:8082/ws
 * WSDL: GET  http://localhost:8082/ws/banking.wsdl
 *
 * Protocolo SOAP:
 *   - Mensajes XML sobre HTTP
 *   - Envelope → Header (autenticación WS-Security) + Body (operación)
 *   - WSDL define el contrato (tipos, operaciones, mensajes)
 *   - XSD define la estructura de los mensajes
 *
 * IMPORTANTE (Clean Architecture):
 *   Este endpoint SOLO traduce SOAP↔dominio.
 *   La lógica de negocio vive en el UseCase, no aquí.
 */
@Slf4j
@Endpoint
@RequiredArgsConstructor
public class BankingTransactionEndpoint {

    private static final String NAMESPACE = "http://banking.co.com/ws/transactions";

    private final ExecuteTransferUseCase executeTransferUseCase;

    /**
     * Consulta de saldo — operación SOAP síncrona.
     *
     * Request XML:
     * <CheckBalanceRequest xmlns="http://banking.co.com/ws/transactions">
     *   <accountId>ACC-001</accountId>
     * </CheckBalanceRequest>
     *
     * Response XML:
     * <CheckBalanceResponse>
     *   <accountId>ACC-001</accountId>
     *   <balance>1500000.00</balance>
     *   <currency>COP</currency>
     *   <status>ACTIVE</status>
     * </CheckBalanceResponse>
     */
    @PayloadRoot(namespace = NAMESPACE, localPart = "CheckBalanceRequest")
    @ResponsePayload
    public CheckBalanceResponse checkBalance(
            @RequestPayload CheckBalanceRequest request) {

        log.info("SOAP CheckBalance: accountId={}", request.getAccountId());

        // Delega al dominio — el endpoint no tiene lógica de negocio
        return executeTransferUseCase.getBalance(request.getAccountId())
                .map(balance -> {
                    CheckBalanceResponse response = new CheckBalanceResponse();
                    response.setAccountId(request.getAccountId());
                    response.setBalance(balance);
                    response.setCurrency("COP");
                    response.setStatus("ACTIVE");
                    return response;
                })
                .block(); // SOAP es síncrono por naturaleza del protocolo
    }

    /**
     * Transferencia interbancaria vía SOAP.
     *
     * Request XML:
     * <InterBankTransferRequest xmlns="http://banking.co.com/ws/transactions">
     *   <sourceAccount>ACC-001</sourceAccount>
     *   <targetAccount>ACC-999</targetAccount>
     *   <amount>500000.00</amount>
     *   <description>Pago servicio XYZ</description>
     * </InterBankTransferRequest>
     */
    @PayloadRoot(namespace = NAMESPACE, localPart = "InterBankTransferRequest")
    @ResponsePayload
    public InterBankTransferResponse interBankTransfer(
            @RequestPayload InterBankTransferRequest request) {

        log.info("SOAP InterBankTransfer: source={}, target={}, amount={}",
                request.getSourceAccount(), request.getTargetAccount(), request.getAmount());

        return executeTransferUseCase
                .transfer(request.getSourceAccount(), request.getTargetAccount(),
                          request.getAmount(), request.getDescription())
                .map(tx -> {
                    InterBankTransferResponse response = new InterBankTransferResponse();
                    response.setTransactionId(tx.getId());
                    response.setStatus(tx.getStatus().name());
                    response.setReferenceCode(tx.getReferenceCode());
                    return response;
                })
                .block();
    }
}
