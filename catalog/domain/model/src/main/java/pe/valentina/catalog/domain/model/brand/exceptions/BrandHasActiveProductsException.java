package pe.valentina.catalog.domain.model.brand.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class BrandHasActiveProductsException extends ConflictException {

    public BrandHasActiveProductsException(UUID id) {
        super("Brand has active products: " + id);
    }
}
