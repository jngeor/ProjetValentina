package pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.NotFoundException;

public class UnitOfMeasureNotFoundException extends NotFoundException {

    public UnitOfMeasureNotFoundException(UUID id) {
        super("Unit of measure not found: " + id);
    }
}
