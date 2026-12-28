package pe.valentina.catalog.domain.model.warehouse.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateWarehouseNameException extends DuplicateException {

    public DuplicateWarehouseNameException(String name) {
        super("Warehouse name already exists in the branch: " + name);
    }
}
