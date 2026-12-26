package pe.valentina.catalog.domain.model.branch.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateBranchNameException extends DuplicateException {

    public DuplicateBranchNameException(String name) {
        super("Branch name already exists: " + name);
    }
}
