package pe.valentina.catalog.domain.model.warehouse.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateWarehouseCodeException extends DuplicateException {

    public DuplicateWarehouseCodeException(String code) {
        super("Warehouse code already exists: " + code);
    }
}
