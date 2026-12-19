package pe.valentina.catalog.domain.model.category.exceptions;

import pe.valentina.catalog.domain.model.exceptions.ConflictException;

public class CategoryMaxDepthExceededException extends ConflictException {

    public CategoryMaxDepthExceededException(int maxDepth) {
        super("Category hierarchy cannot exceed " + maxDepth + " levels");
    }
}
