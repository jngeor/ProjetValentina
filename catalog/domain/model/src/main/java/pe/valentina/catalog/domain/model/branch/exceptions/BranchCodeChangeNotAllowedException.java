package pe.valentina.catalog.domain.model.branch.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class BranchCodeChangeNotAllowedException extends ConflictException {

    public BranchCodeChangeNotAllowedException(UUID id) {
        super("Branch code cannot be changed: " + id);
    }
}
