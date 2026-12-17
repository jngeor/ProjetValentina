package pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.ConflictException;

public class UnitOfMeasureHasActiveProductsException extends ConflictException {

    public UnitOfMeasureHasActiveProductsException(UUID id) {
        super("Unit of measure has active products: " + id);
    }
}
