package pe.valentina.inventory.catalog.domain.model.exceptions;

/**
 * Base for "the operation breaks a business rule given the current state" errors that are not duplicates.
 * Each domain class extends it (ADR 0012).
 */
public abstract class ConflictException extends RuntimeException {

    protected ConflictException(String message) {
        super(message);
    }
}
