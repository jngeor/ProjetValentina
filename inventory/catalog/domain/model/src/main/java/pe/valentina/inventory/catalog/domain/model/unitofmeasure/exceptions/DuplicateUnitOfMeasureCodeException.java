package pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions;

import pe.valentina.inventory.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateUnitOfMeasureCodeException extends DuplicateException {

    public DuplicateUnitOfMeasureCodeException(String code) {
        super("Unit of measure code already exists: " + code);
    }
}
