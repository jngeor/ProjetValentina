package pe.valentina.inventory.catalog.domain.usecase.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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

    // Ropa (1) > Camisas (2) > Manga corta (3)
    private static final Category ROPA = new Category(UUID.randomUUID(), "Ropa", null, null);
    private static final Category CAMISAS = new Category(UUID.randomUUID(), "Camisas", null, ROPA.id());
    private static final Category MANGA_CORTA = new Category(UUID.randomUUID(), "Manga corta", null, CAMISAS.id());
    private static final Category HOGAR = new Category(UUID.randomUUID(), "Hogar", null, null);

    @Mock
    private CategoryRepository repository;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CategoryUseCase useCase;

    @Test
    void createRootDelegatesToRepository() {
        when(repository.create("Ropa", null, null)).thenReturn(Mono.just(ROPA));

        StepVerifier.create(useCase.create("Ropa", null, null))
                .expectNext(ROPA)
                .verifyComplete();
    }

    @Test
    void createChildUpToThirdLevel() {
        when(repository.findById(CAMISAS.id())).thenReturn(Mono.just(CAMISAS));
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
        when(repository.create("Manga corta", null, CAMISAS.id())).thenReturn(Mono.just(MANGA_CORTA));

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
        verify(repository, never()).create(anyString(), any(), any());
    }

    @Test
    void createRejectsFourthLevel() {
        stubBranch();

        StepVerifier.create(useCase.create("Algodón", null, MANGA_CORTA.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryMaxDepthExceededException.class)
                        .hasMessage("Category hierarchy cannot exceed 3 levels"))
                .verify();
        verify(repository, never()).create(anyString(), any(), any());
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
    void updateToRootDelegatesToRepository() {
        Category moved = new Category(CAMISAS.id(), "Camisas", null, null);
        when(repository.update(moved)).thenReturn(Mono.just(moved));

        StepVerifier.create(useCase.update(moved))
                .expectNext(moved)
                .verifyComplete();
    }

    @Test
    void updateMovesSubtreeWithinMaxDepth() {
        Category moved = new Category(CAMISAS.id(), "Camisas", null, HOGAR.id());
        when(repository.findById(HOGAR.id())).thenReturn(Mono.just(HOGAR));
        when(repository.findChildren(CAMISAS.id())).thenReturn(Flux.just(MANGA_CORTA));
        when(repository.findChildren(MANGA_CORTA.id())).thenReturn(Flux.empty());
        when(repository.update(moved)).thenReturn(Mono.just(moved));

        StepVerifier.create(useCase.update(moved))
                .expectNext(moved)
                .verifyComplete();
    }

    @Test
    void updateRejectsItselfAsParent() {
        Category changed = new Category(ROPA.id(), "Ropa", null, ROPA.id());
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
        Category changed = new Category(ROPA.id(), "Ropa", null, MANGA_CORTA.id());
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

        StepVerifier.create(useCase.update(new Category(HOGAR.id(), "Hogar", null, parentId)))
                .expectError(ParentCategoryNotFoundException.class)
                .verify();
        verify(repository, never()).update(any());
    }

    @Test
    void updateRejectsMoveThatExceedsMaxDepth() {
        // Moving Hogar > Cocina under Camisas would put Cocina on level 4.
        Category cocina = new Category(UUID.randomUUID(), "Cocina", null, HOGAR.id());
        Category moved = new Category(HOGAR.id(), "Hogar", null, CAMISAS.id());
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
        when(repository.delete(MANGA_CORTA.id())).thenReturn(Mono.empty());

        StepVerifier.create(useCase.delete(MANGA_CORTA.id()))
                .verifyComplete();
        verify(repository).delete(MANGA_CORTA.id());
    }

    @Test
    void deleteRejectsCategoryWithActiveChildren() {
        when(repository.findChildren(ROPA.id())).thenReturn(Flux.just(CAMISAS));

        StepVerifier.create(useCase.delete(ROPA.id()))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryHasActiveChildrenException.class)
                        .hasMessage("Category has active children: " + ROPA.id()))
                .verify();
        verify(repository, never()).delete(any());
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
        verify(repository, never()).delete(any());
    }

    private void stubBranch() {
        when(repository.findById(MANGA_CORTA.id())).thenReturn(Mono.just(MANGA_CORTA));
        when(repository.findById(CAMISAS.id())).thenReturn(Mono.just(CAMISAS));
        when(repository.findById(ROPA.id())).thenReturn(Mono.just(ROPA));
    }
}
