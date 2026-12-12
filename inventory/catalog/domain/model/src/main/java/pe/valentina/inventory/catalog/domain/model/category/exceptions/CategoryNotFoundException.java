package pe.valentina.inventory.catalog.domain.model.category.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.NotFoundException;

public class CategoryNotFoundException extends NotFoundException {

    public CategoryNotFoundException(UUID id) {
        super("Category not found: " + id);
    }
}
