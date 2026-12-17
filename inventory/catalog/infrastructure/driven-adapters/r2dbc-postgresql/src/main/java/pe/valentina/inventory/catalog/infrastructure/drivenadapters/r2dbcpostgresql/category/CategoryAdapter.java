package pe.valentina.inventory.catalog.infrastructure.drivenadapters.r2dbcpostgresql.category;

import java.time.Instant;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import pe.valentina.inventory.catalog.domain.model.category.Category;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.DuplicateCategoryNameException;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.ParentCategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Repository
public class CategoryAdapter implements CategoryRepository {

    /** Name of the parent foreign key in V2__create_category.sql; any other violation is the unique name index. */
    private static final String PARENT_FOREIGN_KEY = "category_parent_category_id_fk";

    private final CategoryEntityRepository repository;
    private final R2dbcEntityTemplate template;

    CategoryAdapter(CategoryEntityRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<Category> create(String name, String description, UUID parentCategoryId, Instant createdAt) {
        return template.insert(new CategoryEntity(UUID.randomUUID(), name, description, parentCategoryId, true,
                        createdAt, createdAt))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, name, parentCategoryId))
                .map(CategoryAdapter::toDomain)
                .doOnNext(created -> log.info("Category created: id={}, name={}", created.id(), created.name()));
    }

    @Override
    public Mono<Category> findById(UUID id) {
        return repository.findByIdAndActiveTrue(id)
                .map(CategoryAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding category by id={}", id));
    }

    @Override
    public Flux<Category> findAll() {
        return repository.findAllByActiveTrue()
                .map(CategoryAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding all categories"));
    }

    @Override
    public Flux<Category> findChildren(UUID parentCategoryId) {
        return repository.findAllByParentCategoryIdAndActiveTrue(parentCategoryId)
                .map(CategoryAdapter::toDomain)
                .doOnSubscribe(subscription -> log.debug("Finding children of category id={}", parentCategoryId));
    }

    @Override
    public Mono<Category> update(Category category) {
        return repository.findByIdAndActiveTrue(category.id())
                .flatMap(current -> repository.save(new CategoryEntity(current.id(), category.name(),
                        category.description(), category.parentCategoryId(), true, current.createdAt(), category.updatedAt())))
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> translate(error, category.name(), category.parentCategoryId()))
                .map(CategoryAdapter::toDomain)
                .doOnNext(updated -> log.info("Category updated: id={}, name={}", updated.id(), updated.name()))
                .switchIfEmpty(Mono.defer(() -> {
                    log.warn("Category not found for update: id={}", category.id());
                    return Mono.error(new CategoryNotFoundException(category.id()));
                }));
    }

    @Override
    public Mono<Void> delete(UUID id, Instant deletedAt) {
        return repository.deactivate(id, deletedAt)
                .flatMap(deactivated -> {
                    if (deactivated > 0) {
                        log.info("Category deleted: id={}", id);
                        return Mono.<Void>empty();
                    }
                    log.warn("Category not found for delete: id={}", id);
                    return Mono.<Void>error(new CategoryNotFoundException(id));
                });
    }

    private static RuntimeException translate(DataIntegrityViolationException error, String name,
                                              UUID parentCategoryId) {
        if (String.valueOf(error.getMessage()).contains(PARENT_FOREIGN_KEY)) {
            return new ParentCategoryNotFoundException(parentCategoryId);
        }
        return new DuplicateCategoryNameException(name);
    }

    private static Category toDomain(CategoryEntity entity) {
        return new Category(entity.id(), entity.name(), entity.description(), entity.parentCategoryId(),
                entity.createdAt(), entity.updatedAt());
    }
}
