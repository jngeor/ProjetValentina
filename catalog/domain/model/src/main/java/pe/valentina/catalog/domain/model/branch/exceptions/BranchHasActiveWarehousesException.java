package pe.valentina.catalog.domain.model.branch.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class BranchHasActiveWarehousesException extends ConflictException {

    public BranchHasActiveWarehousesException(UUID id) {
        super("Branch has active warehouses: " + id);
    }
}
