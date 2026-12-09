package pe.valentina.inventory.catalog.domain.model.exceptions;

/**
 * Base for "another active record already has this unique value" errors. Each domain class extends it (ADR 0012).
 */
public abstract class DuplicateException extends RuntimeException {

    protected DuplicateException(String message) {
        super(message);
    }
}
