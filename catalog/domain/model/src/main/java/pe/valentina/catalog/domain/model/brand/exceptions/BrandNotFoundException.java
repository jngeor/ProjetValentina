package pe.valentina.catalog.domain.model.brand.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.NotFoundException;

public class BrandNotFoundException extends NotFoundException {

    public BrandNotFoundException(UUID id) {
        super("Brand not found: " + id);
    }
}
