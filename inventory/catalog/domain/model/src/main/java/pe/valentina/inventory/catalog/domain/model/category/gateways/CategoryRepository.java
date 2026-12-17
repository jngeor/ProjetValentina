package pe.valentina.inventory.catalog.domain.model.category.gateways;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.category.Category;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface CategoryRepository {

    Mono<Category> create(String name, String description, UUID parentCategoryId, Instant createdAt);

    Mono<Category> findById(UUID id);

    Flux<Category> findAll();

    Flux<Category> findChildren(UUID parentCategoryId);

    Mono<Category> update(Category category);

    Mono<Void> delete(UUID id, Instant deletedAt);
}
