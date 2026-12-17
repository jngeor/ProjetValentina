package pe.valentina.inventory.catalog.domain.model.product.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.NotFoundException;

public class ProductNotFoundException extends NotFoundException {

    public ProductNotFoundException(UUID id) {
        super("Product not found: " + id);
    }
}
