package pe.valentina.inventory.catalog.domain.model.product.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.ConflictException;

public class ProductTypeChangeNotAllowedException extends ConflictException {

    public ProductTypeChangeNotAllowedException(UUID id) {
        super("Product type cannot be changed: " + id);
    }
}
