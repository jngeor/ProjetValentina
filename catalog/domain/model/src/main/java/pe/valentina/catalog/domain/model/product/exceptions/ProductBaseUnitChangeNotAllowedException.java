package pe.valentina.catalog.domain.model.product.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class ProductBaseUnitChangeNotAllowedException extends ConflictException {

    public ProductBaseUnitChangeNotAllowedException(UUID id) {
        super("Product base unit of measure cannot be changed: " + id);
    }
}
