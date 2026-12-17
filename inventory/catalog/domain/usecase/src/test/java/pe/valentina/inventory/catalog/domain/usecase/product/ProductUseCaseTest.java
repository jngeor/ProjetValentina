package pe.valentina.inventory.catalog.domain.usecase.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.valentina.inventory.catalog.domain.model.category.Category;
import pe.valentina.inventory.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.inventory.catalog.domain.model.product.Product;
import pe.valentina.inventory.catalog.domain.model.product.ProductType;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductBaseUnitChangeNotAllowedException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductNotFoundException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductSkuChangeNotAllowedException;
import pe.valentina.inventory.catalog.domain.model.product.exceptions.ProductTypeChangeNotAllowedException;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class ProductUseCaseTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-17T15:30:00Z");
    private static final Category ROPA = new Category(UUID.randomUUID(), "Ropa", null, null, CREATED_AT, CREATED_AT);
    private static final Category HOGAR =
            new Category(UUID.randomUUID(), "Hogar", null, null, CREATED_AT, CREATED_AT);
    private static final UnitOfMeasure UND =
            new UnitOfMeasure(UUID.randomUUID(), "UND", "Unidad", CREATED_AT, CREATED_AT);
    private static final Product CAMISA = new Product(UUID.randomUUID(), "CAM-001", "Camisa", null, ROPA.id(),
            UND.id(), ProductType.GOOD, CREATED_AT, CREATED_AT);

    @Mock
    private ProductRepository repository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UnitOfMeasureRepository unitOfMeasureRepository;

    private ProductUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new ProductUseCase(repository, categoryRepository, unitOfMeasureRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createValidatesCategoryAndUnitThenDelegatesWithServerTime() {
        when(categoryRepository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(unitOfMeasureRepository.findById(UND.id())).thenReturn(Mono.just(UND));
        when(repository.create("CAM-001", "Camisa", null, ROPA.id(), UND.id(), ProductType.GOOD, NOW))
                .thenReturn(Mono.just(CAMISA));

        StepVerifier.create(useCase.create("CAM-001", "Camisa", null, ROPA.id(), UND.id(), ProductType.GOOD))
                .expectNext(CAMISA)
                .verifyComplete();
    }

    @Test
    void createRejectsMissingCategory() {
        UUID categoryId = UUID.randomUUID();
        when(categoryRepository.findById(categoryId)).thenReturn(Mono.empty());
        when(unitOfMeasureRepository.findById(UND.id())).thenReturn(Mono.just(UND));

        StepVerifier.create(useCase.create("CAM-001", "Camisa", null, categoryId, UND.id(), ProductType.GOOD))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + categoryId))
                .verify();
        verify(repository, never()).create(anyString(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void createRejectsMissingUnitOfMeasure() {
        UUID unitId = UUID.randomUUID();
        when(categoryRepository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(unitOfMeasureRepository.findById(unitId)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.create("CAM-001", "Camisa", null, ROPA.id(), unitId, ProductType.GOOD))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureNotFoundException.class)
                        .hasMessage("Unit of measure not found: " + unitId))
                .verify();
        verify(repository, never()).create(anyString(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void findByIdDelegatesToRepository() {
        when(repository.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));

        StepVerifier.create(useCase.findById(CAMISA.id()))
                .expectNext(CAMISA)
                .verifyComplete();
    }

    @Test
    void findBySkuDelegatesToRepository() {
        when(repository.findBySku("cam-001")).thenReturn(Mono.just(CAMISA));

        StepVerifier.create(useCase.findBySku("cam-001"))
                .expectNext(CAMISA)
                .verifyComplete();
    }

    @Test
    void findAllDelegatesToRepository() {
        when(repository.findAll()).thenReturn(Flux.just(CAMISA));

        StepVerifier.create(useCase.findAll())
                .expectNext(CAMISA)
                .verifyComplete();
    }

    @Test
    void findByCategoryIdReturnsProductsOfExistingCategory() {
        when(categoryRepository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(repository.findByCategoryId(ROPA.id())).thenReturn(Flux.just(CAMISA));

        StepVerifier.create(useCase.findByCategoryId(ROPA.id()))
                .expectNext(CAMISA)
                .verifyComplete();
    }

    @Test
    void findByCategoryIdFailsForMissingCategory() {
        UUID categoryId = UUID.randomUUID();
        when(categoryRepository.findById(categoryId)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.findByCategoryId(categoryId))
                .expectError(CategoryNotFoundException.class)
                .verify();
        verify(repository, never()).findByCategoryId(any());
    }

    @Test
    void updateChangesMutableFieldsAndStampsUpdatedAt() {
        Product changed = new Product(CAMISA.id(), "CAM-001", "Camisa blanca", "Algodón", HOGAR.id(), UND.id(),
                ProductType.GOOD, null, null);
        Product stamped = new Product(CAMISA.id(), "CAM-001", "Camisa blanca", "Algodón", HOGAR.id(), UND.id(),
                ProductType.GOOD, null, NOW);
        Product updated = new Product(CAMISA.id(), "CAM-001", "Camisa blanca", "Algodón", HOGAR.id(), UND.id(),
                ProductType.GOOD, CREATED_AT, NOW);
        when(repository.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));
        when(categoryRepository.findById(HOGAR.id())).thenReturn(Mono.just(HOGAR));
        when(repository.update(stamped)).thenReturn(Mono.just(updated));

        StepVerifier.create(useCase.update(changed))
                .expectNext(updated)
                .verifyComplete();
    }

    @Test
    void updateFailsForMissingProduct() {
        when(repository.findById(CAMISA.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.update(CAMISA))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ProductNotFoundException.class)
                        .hasMessage("Product not found: " + CAMISA.id()))
                .verify();
    }

    @Test
    void updateRejectsSkuChange() {
        when(repository.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));

        StepVerifier.create(useCase.update(new Product(CAMISA.id(), "CAM-002", "Camisa", null, ROPA.id(),
                        UND.id(), ProductType.GOOD, null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ProductSkuChangeNotAllowedException.class)
                        .hasMessage("Product sku cannot be changed: " + CAMISA.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsBaseUnitChange() {
        when(repository.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));

        StepVerifier.create(useCase.update(new Product(CAMISA.id(), "CAM-001", "Camisa", null, ROPA.id(),
                        UUID.randomUUID(), ProductType.GOOD, null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ProductBaseUnitChangeNotAllowedException.class)
                        .hasMessage("Product base unit of measure cannot be changed: " + CAMISA.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsTypeChange() {
        when(repository.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));

        StepVerifier.create(useCase.update(new Product(CAMISA.id(), "CAM-001", "Camisa", null, ROPA.id(),
                        UND.id(), ProductType.SERVICE, null, null)))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ProductTypeChangeNotAllowedException.class)
                        .hasMessage("Product type cannot be changed: " + CAMISA.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsMissingCategory() {
        UUID categoryId = UUID.randomUUID();
        when(repository.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));
        when(categoryRepository.findById(categoryId)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.update(new Product(CAMISA.id(), "CAM-001", "Camisa", null, categoryId,
                        UND.id(), ProductType.GOOD, null, null)))
                .expectError(CategoryNotFoundException.class)
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void deleteDelegatesWithServerTime() {
        when(repository.delete(CAMISA.id(), NOW)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(CAMISA.id()))
                .verifyComplete();
        verify(repository).delete(CAMISA.id(), NOW);
    }
}
