package pe.valentina.catalog.domain.model.product.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateProductNameException extends DuplicateException {

    public DuplicateProductNameException(String name) {
        super("Product name already exists for the same brand: " + name);
    }
}
