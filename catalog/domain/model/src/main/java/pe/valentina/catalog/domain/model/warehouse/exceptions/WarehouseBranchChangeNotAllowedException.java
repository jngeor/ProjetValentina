package pe.valentina.catalog.domain.model.warehouse.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class WarehouseBranchChangeNotAllowedException extends ConflictException {

    public WarehouseBranchChangeNotAllowedException(UUID id) {
        super("Warehouse branch cannot be changed: " + id);
    }
}
