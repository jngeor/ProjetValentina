package pe.valentina.inventory.catalog.domain.usecase.category;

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
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class CategoryUseCaseTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-17T15:30:00Z");

    // Ropa (1) > Camisas (2) > Manga corta (3)
    private static final Category ROPA = category("Ropa", null);
    private static final Category CAMISAS = category("Camisas", ROPA.id());
    private static final Category MANGA_CORTA = category("Manga corta", CAMISAS.id());
    private static final Category HOGAR = category("Hogar", null);

    @Mock
    private CategoryRepository repository;

    @Mock
    private ProductRepository productRepository;

    private CategoryUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new CategoryUseCase(repository, productRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createRootDelegatesWithServerTime() {
        when(repository.create("Ropa", null, null, NOW)).thenReturn(Mono.just(ROPA));

        StepVerifier.create(useCase.create("Ropa", null, null))
                .expectNext(ROPA)
                .verifyComplete();
    }

    @Test
    void createChildUpToThirdLevel() {
        when(repository.findById(CAMISAS.id())).thenReturn(Mono.just(CAMISAS));
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(repository.create("Manga corta", null, CAMISAS.id(), NOW)).thenReturn(Mono.just(MANGA_CORTA));

        StepVerifier.create(useCase.create("Manga corta", null, CAMISAS.id()))
                .expectNext(MANGA_CORTA)
                .verifyComplete();
    }

    @Test
    void createRejectsMissingParent() {
        UUID parentId = UUID.randomUUID();
        when(repository.findById(parentId)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.create("Camisas", null, parentId))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ParentCategoryNotFoundException.class)
                        .hasMessage("Parent category not found: " + parentId))
                .verify();
        verify(repository, never()).create(anyString(), any(), any(), any());
    }

    @Test
    void createRejectsFourthLevel() {
        stubBranch();

        StepVerifier.create(useCase.create("Algodón", null, MANGA_CORTA.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryMaxDepthExceededException.class)
                        .hasMessage("Category hierarchy cannot exceed 3 levels"))
                .verify();
        verify(repository, never()).create(anyString(), any(), any(), any());
    }

    @Test
    void findByIdDelegatesToRepository() {
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));

        StepVerifier.create(useCase.findById(ROPA.id()))
                .expectNext(ROPA)
                .verifyComplete();
    }

    @Test
    void findAllDelegatesToRepository() {
        when(repository.findAll()).thenReturn(Flux.just(ROPA, HOGAR));

        StepVerifier.create(useCase.findAll())
                .expectNext(ROPA, HOGAR)
                .verifyComplete();
    }

    @Test
    void findChildrenReturnsChildrenOfExistingCategory() {
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(repository.findChildren(ROPA.id())).thenReturn(Flux.just(CAMISAS));

        StepVerifier.create(useCase.findChildren(ROPA.id()))
                .expectNext(CAMISAS)
                .verifyComplete();
    }

    @Test
    void findChildrenFailsForMissingCategory() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Mono.empty());
        when(repository.findChildren(id)).thenReturn(Flux.empty());

        StepVerifier.create(useCase.findChildren(id))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + id))
                .verify();
    }

    @Test
    void updateToRootStampsUpdatedAtWithServerTime() {
        Category moved = new Category(CAMISAS.id(), "Camisas", null, null, null, null);
        when(repository.update(stamped(moved))).thenReturn(Mono.just(stamped(moved)));

        StepVerifier.create(useCase.update(moved))
                .expectNext(stamped(moved))
                .verifyComplete();
    }

    @Test
    void updateMovesSubtreeWithinMaxDepth() {
        Category moved = new Category(CAMISAS.id(), "Camisas", null, HOGAR.id(), null, null);
        when(repository.findById(HOGAR.id())).thenReturn(Mono.just(HOGAR));
        when(repository.findChildren(CAMISAS.id())).thenReturn(Flux.just(MANGA_CORTA));
        when(repository.findChildren(MANGA_CORTA.id())).thenReturn(Flux.empty());
        when(repository.update(stamped(moved))).thenReturn(Mono.just(stamped(moved)));

        StepVerifier.create(useCase.update(moved))
                .expectNext(stamped(moved))
                .verifyComplete();
    }

    @Test
    void updateRejectsItselfAsParent() {
        Category changed = new Category(ROPA.id(), "Ropa", null, ROPA.id(), null, null);
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));

        StepVerifier.create(useCase.update(changed))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryCycleException.class)
                        .hasMessage("Category cannot have itself or a descendant as parent: "
                                + ROPA.id() + " -> " + ROPA.id()))
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsDescendantAsParent() {
        Category changed = new Category(ROPA.id(), "Ropa", null, MANGA_CORTA.id(), null, null);
        stubBranch();

        StepVerifier.create(useCase.update(changed))
                .expectError(CategoryCycleException.class)
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsMissingParent() {
        UUID parentId = UUID.randomUUID();
        when(repository.findById(parentId)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.update(new Category(HOGAR.id(), "Hogar", null, parentId, null, null)))
                .expectError(ParentCategoryNotFoundException.class)
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsMoveThatExceedsMaxDepth() {
        // Moving Hogar > Cocina under Camisas would put Cocina on level 4.
        Category cocina = new Category(UUID.randomUUID(), "Cocina", null, HOGAR.id(), null, null);
        Category moved = new Category(HOGAR.id(), "Hogar", null, CAMISAS.id(), null, null);
        when(repository.findById(CAMISAS.id())).thenReturn(Mono.just(CAMISAS));
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(repository.findChildren(HOGAR.id())).thenReturn(Flux.just(cocina));
        when(repository.findChildren(cocina.id())).thenReturn(Flux.empty());

        StepVerifier.create(useCase.update(moved))
                .expectError(CategoryMaxDepthExceededException.class)
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void deleteDelegatesWhenCategoryHasNoActiveChildrenNorProducts() {
        when(repository.findChildren(MANGA_CORTA.id())).thenReturn(Flux.empty());
        when(productRepository.existsByCategoryId(MANGA_CORTA.id())).thenReturn(Mono.just(false));
        when(repository.delete(MANGA_CORTA.id(), NOW)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(MANGA_CORTA.id()))
                .verifyComplete();
        verify(repository).delete(MANGA_CORTA.id(), NOW);
    }

    @Test
    void deleteRejectsCategoryWithActiveChildren() {
        when(repository.findChildren(ROPA.id())).thenReturn(Flux.just(CAMISAS));

        StepVerifier.create(useCase.delete(ROPA.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryHasActiveChildrenException.class)
                        .hasMessage("Category has active children: " + ROPA.id()))
                .verify();
        verify(repository, never()).delete(any(), any());
    }

    @Test
    void deleteRejectsCategoryWithActiveProducts() {
        when(repository.findChildren(MANGA_CORTA.id())).thenReturn(Flux.empty());
        when(productRepository.existsByCategoryId(MANGA_CORTA.id())).thenReturn(Mono.just(true));

        StepVerifier.create(useCase.delete(MANGA_CORTA.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryHasActiveProductsException.class)
                        .hasMessage("Category has active products: " + MANGA_CORTA.id()))
                .verify();
        verify(repository, never()).delete(any(), any());
    }

    private static Category category(String name, UUID parentCategoryId) {
        return new Category(UUID.randomUUID(), name, null, parentCategoryId, CREATED_AT, CREATED_AT);
    }

    private static Category stamped(Category category) {
        return new Category(category.id(), category.name(), category.description(), category.parentCategoryId(),
                null, NOW);
    }

    private void stubBranch() {
        when(repository.findById(MANGA_CORTA.id())).thenReturn(Mono.just(MANGA_CORTA));
        when(repository.findById(CAMISAS.id())).thenReturn(Mono.just(CAMISAS));
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
    }
}
