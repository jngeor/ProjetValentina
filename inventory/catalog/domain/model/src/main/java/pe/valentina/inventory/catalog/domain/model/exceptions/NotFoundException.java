package pe.valentina.inventory.catalog.domain.model.exceptions;

/**
 * Base for "the requested record does not exist" errors. Each domain class extends it (ADR 0012).
 */
public abstract class NotFoundException extends RuntimeException {

    protected NotFoundException(String message) {
        super(message);
    }
}
