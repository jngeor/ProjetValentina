package pe.valentina.inventory.catalog.domain.usecase.category;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import pe.valentina.inventory.catalog.domain.model.category.Category;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryCycleException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryHasActiveChildrenException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryHasActiveProductsException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryMaxDepthExceededException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.ParentCategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Category operations plus the hierarchy rules of ADR 0016: the parent must exist, no cycles,
 * at most {@value #MAX_DEPTH} levels and no deleting a category with active children or products (ADR 0017).
 * The use case stamps createdAt/updatedAt with the server clock (ADR 0018).
 */
@RequiredArgsConstructor
public class CategoryUseCase {

    static final int MAX_DEPTH = 3;

    private final CategoryRepository repository;
    private final ProductRepository productRepository;
    private final Clock clock;

    public Mono<Category> create(String name, String description, UUID parentCategoryId) {
        if (parentCategoryId == null) {
            return repository.create(name, description, null, clock.instant());
        }
        return ancestorsFrom(parentCategoryId)
                .flatMap(ancestors -> ancestors.size() + 1 > MAX_DEPTH
                        ? Mono.<Category>error(new CategoryMaxDepthExceededException(MAX_DEPTH))
                        : repository.create(name, description, parentCategoryId, clock.instant()));
    }

    public Mono<Category> findById(UUID id) {
        return repository.findById(id);
    }

    public Flux<Category> findAll() {
        return repository.findAll();
    }

    public Flux<Category> findChildren(UUID id) {
        return repository.findById(id)
                .switchIfEmpty(Mono.error(() -> new CategoryNotFoundException(id)))
                .thenMany(repository.findChildren(id));
    }

    public Mono<Category> update(Category changes) {
        Category category = new Category(changes.id(), changes.name(), changes.description(),
                changes.parentCategoryId(), changes.createdAt(), clock.instant());
        if (category.parentCategoryId() == null) {
            return repository.update(category);
        }
        return ancestorsFrom(category.parentCategoryId())
                .flatMap(ancestors -> {
                    if (ancestors.contains(category.id())) {
                        return Mono.error(new CategoryCycleException(category.id(), category.parentCategoryId()));
                    }
                    return height(category.id())
                            .flatMap(height -> ancestors.size() + height > MAX_DEPTH
                                    ? Mono.<Category>error(new CategoryMaxDepthExceededException(MAX_DEPTH))
                                    : repository.update(category));
                });
    }

    public Mono<Void> delete(UUID id) {
        return repository.findChildren(id)
                .hasElements()
                .flatMap(hasChildren -> hasChildren
                        ? Mono.<Boolean>error(new CategoryHasActiveChildrenException(id))
                        : productRepository.existsByCategoryId(id))
                .flatMap(hasProducts -> hasProducts
                        ? Mono.<Void>error(new CategoryHasActiveProductsException(id))
                        : repository.delete(id, clock.instant()));
    }

    /** Ids from the given parent up to its root, parent first. Fails if the parent is missing or inactive. */
    private Mono<List<UUID>> ancestorsFrom(UUID parentCategoryId) {
        return repository.findById(parentCategoryId)
                .switchIfEmpty(Mono.error(() -> new ParentCategoryNotFoundException(parentCategoryId)))
                .expand(current -> current.parentCategoryId() == null
                        ? Mono.empty()
                        : repository.findById(current.parentCategoryId()))
                .map(Category::id)
                .collectList();
    }

    /** Levels of the subtree rooted at the given category, counting itself (a leaf has height 1). */
    private Mono<Integer> height(UUID id) {
        return repository.findChildren(id)
                .flatMap(child -> height(child.id()))
                .reduce(0, Math::max)
                .map(childrenHeight -> childrenHeight + 1);
    }
}
