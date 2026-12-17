package pe.valentina.inventory.catalog.domain.model.product.gateways;

import java.time.Instant;
import java.util.UUID;

import pe.valentina.inventory.catalog.domain.model.product.Product;
import pe.valentina.inventory.catalog.domain.model.product.ProductType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProductRepository {

    Mono<Product> create(String sku, String name, String description, UUID categoryId, UUID baseUnitOfMeasureId,
                         ProductType type, Instant createdAt);

    Mono<Product> findById(UUID id);

    Mono<Product> findBySku(String sku);

    Flux<Product> findAll();

    Flux<Product> findByCategoryId(UUID categoryId);

    Mono<Boolean> existsByCategoryId(UUID categoryId);

    Mono<Boolean> existsByBaseUnitOfMeasureId(UUID baseUnitOfMeasureId);

    Mono<Product> update(Product product);

    Mono<Void> delete(UUID id, Instant deletedAt);
}
