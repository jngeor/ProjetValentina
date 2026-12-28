package pe.valentina.catalog.domain.model.warehouse.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class WarehouseCodeChangeNotAllowedException extends ConflictException {

    public WarehouseCodeChangeNotAllowedException(UUID id) {
        super("Warehouse code cannot be changed: " + id);
    }
}
