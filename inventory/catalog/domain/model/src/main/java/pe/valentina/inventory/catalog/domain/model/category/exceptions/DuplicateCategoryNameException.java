package pe.valentina.inventory.catalog.domain.model.category.exceptions;

import pe.valentina.inventory.catalog.domain.model.exceptions.DuplicateException;

public class DuplicateCategoryNameException extends DuplicateException {

    public DuplicateCategoryNameException(String name) {
        super("Category name already exists under the same parent: " + name);
    }
}
