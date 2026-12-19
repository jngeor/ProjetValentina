package pe.valentina.catalog.domain.model.category.exceptions;

import java.util.UUID;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class CategoryHasActiveChildrenException extends ConflictException {

    public CategoryHasActiveChildrenException(UUID id) {
        super("Category has active children: " + id);
    }
}
