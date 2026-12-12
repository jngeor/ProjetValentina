package pe.valentina.inventory.catalog.domain.model.category.exceptions;

import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.exceptions.ConflictException;

public class CategoryCycleException extends ConflictException {

    public CategoryCycleException(UUID id, UUID parentCategoryId) {
        super("Category cannot have itself or a descendant as parent: " + id + " -> " + parentCategoryId);
    }
}
