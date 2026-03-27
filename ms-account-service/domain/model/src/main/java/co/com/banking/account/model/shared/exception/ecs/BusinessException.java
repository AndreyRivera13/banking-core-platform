package co.com.banking.account.model.shared.exception.ecs;

/**
 * Excepción de negocio del dominio.
 * Manifiesto: debe extender BusinessExceptionECS.
 */
public class BusinessException extends BusinessExceptionECS {

    public BusinessException(ErrorManagement error) {
        super(error);
    }
}
