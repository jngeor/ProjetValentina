package pe.valentina.inventory.catalog.domain.model.category.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.ConflictException;

public class CategoryHasActiveProductsException extends ConflictException {

    public CategoryHasActiveProductsException(UUID id) {
        super("Category has active products: " + id);
    }
}
