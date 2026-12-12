package pe.valentina.inventory.catalog.domain.model.category.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.NotFoundException;

public class ParentCategoryNotFoundException extends NotFoundException {

    public ParentCategoryNotFoundException(UUID parentCategoryId) {
        super("Parent category not found: " + parentCategoryId);
    }
}
