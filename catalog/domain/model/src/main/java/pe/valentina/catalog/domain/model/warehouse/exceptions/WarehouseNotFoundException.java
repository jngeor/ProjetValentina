package pe.valentina.catalog.domain.model.warehouse.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.NotFoundException;

public class WarehouseNotFoundException extends NotFoundException {

    public WarehouseNotFoundException(UUID id) {
        super("Warehouse not found: " + id);
    }
}
