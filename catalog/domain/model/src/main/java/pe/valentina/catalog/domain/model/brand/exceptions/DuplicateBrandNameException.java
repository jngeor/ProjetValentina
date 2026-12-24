package pe.valentina.catalog.domain.model.brand.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateBrandNameException extends DuplicateException {

    public DuplicateBrandNameException(String name) {
        super("Brand name already exists: " + name);
    }
}
