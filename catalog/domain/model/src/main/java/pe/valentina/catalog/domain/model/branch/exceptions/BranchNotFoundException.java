package pe.valentina.catalog.domain.model.branch.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.NotFoundException;

public class BranchNotFoundException extends NotFoundException {

    public BranchNotFoundException(UUID id) {
        super("Branch not found: " + id);
    }
}
