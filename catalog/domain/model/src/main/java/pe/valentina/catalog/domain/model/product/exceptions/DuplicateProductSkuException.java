package pe.valentina.catalog.domain.model.product.exceptions;

import pe.valentina.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateProductSkuException extends DuplicateException {

    public DuplicateProductSkuException(String sku) {
        super("Product sku already exists: " + sku);
    }
}
