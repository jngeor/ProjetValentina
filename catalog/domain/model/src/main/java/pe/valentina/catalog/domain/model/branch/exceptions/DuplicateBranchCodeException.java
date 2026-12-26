package pe.valentina.catalog.domain.model.branch.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateBranchCodeException extends DuplicateException {

    public DuplicateBranchCodeException(String code) {
        super("Branch code already exists: " + code);
    }
}
