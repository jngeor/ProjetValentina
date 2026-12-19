package pe.valentina.catalog.domain.model.product.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class ProductSkuChangeNotAllowedException extends ConflictException {

    public ProductSkuChangeNotAllowedException(UUID id) {
        super("Product sku cannot be changed: " + id);
    }
}
