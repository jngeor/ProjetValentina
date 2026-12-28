package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import pe.valentina.catalog.domain.model.category.Category;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryCycleException;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryHasActiveChildrenException;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryHasActiveProductsException;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryMaxDepthExceededException;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.catalog.domain.model.category.exceptions.DuplicateCategoryNameException;
import pe.valentina.catalog.domain.model.category.exceptions.ParentCategoryNotFoundException;
import pe.valentina.catalog.domain.usecase.category.CategoryUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.RouterRest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.BranchHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.BrandHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.WarehouseHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class CategoryRouterTest {

    private static final String BASE = "/api/v1/categories";
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-17T15:30:00.123456Z");
    private static final Category ROPA =
            new Category(UUID.randomUUID(), "Ropa", "Prendas de vestir", null, CREATED_AT, CREATED_AT);
    private static final Category CAMISAS =
            new Category(UUID.randomUUID(), "Camisas", null, ROPA.id(), CREATED_AT, CREATED_AT);

    private CategoryUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(CategoryUseCase.class);
        CategoryHandler handler = new CategoryHandler(
                useCase, Validation.buildDefaultValidatorFactory().getValidator());
        client = WebTestClient.bindToRouterFunction(new RouterRest().routerFunction(
                        mock(UnitOfMeasureHandler.class), handler, mock(ProductHandler.class), mock(BrandHandler.class),
                        mock(BranchHandler.class),
                        mock(WarehouseHandler.class), new ErrorHandler()))
                .build();
    }

    @Test
    void createReturnsCreatedCategory() {
        when(useCase.create("Camisas", null, ROPA.id())).thenReturn(Mono.just(CAMISAS));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Camisas", "parentCategoryId", ROPA.id()))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.code").isEqualTo(201)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(CAMISAS.id().toString())
                .jsonPath("$.data.name").isEqualTo("Camisas")
                .jsonPath("$.data.description").isEmpty()
                .jsonPath("$.data.parentCategoryId").isEqualTo(ROPA.id().toString())
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void createRejectsInvalidBody() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "", "description", "D".repeat(256)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data[0]").isEqualTo("description: must have at most 255 characters")
                .jsonPath("$.data[1]").isEqualTo("name: must not be blank");
    }

    @Test
    void createRejectsMissingBody() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data").isEqualTo("Request body is required");
    }

    @Test
    void createRejectsInvalidParentId() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Camisas", "parentCategoryId", "not-a-uuid"))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void createReturnsNotFoundOnMissingParent() {
        UUID parentId = UUID.randomUUID();
        when(useCase.create("Camisas", null, parentId))
                .thenReturn(Mono.error(new ParentCategoryNotFoundException(parentId)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Camisas", "parentCategoryId", parentId))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Parent category not found: " + parentId);
    }

    @Test
    void createReturnsConflictOnDuplicateName() {
        when(useCase.create("Ropa", null, null)).thenReturn(Mono.error(new DuplicateCategoryNameException("Ropa")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Ropa"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Category name already exists under the same parent: Ropa");
    }

    @Test
    void createReturnsConflictOnMaxDepth() {
        when(useCase.create("Algodón", null, CAMISAS.id()))
                .thenReturn(Mono.error(new CategoryMaxDepthExceededException(3)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Algodón", "parentCategoryId", CAMISAS.id()))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo(409)
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Category hierarchy cannot exceed 3 levels");
    }

    @Test
    void findAllReturnsCategories() {
        when(useCase.findAll()).thenReturn(Flux.just(ROPA, CAMISAS));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.length()").isEqualTo(2)
                .jsonPath("$.data[0].name").isEqualTo("Ropa")
                .jsonPath("$.data[0].description").isEqualTo("Prendas de vestir");
    }

    @Test
    void findByIdReturnsCategory() {
        when(useCase.findById(ROPA.id())).thenReturn(Mono.just(ROPA));

        client.get().uri(BASE + "/{id}", ROPA.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.name").isEqualTo("Ropa");
    }

    @Test
    void findByIdReturnsNotFound() {
        when(useCase.findById(ROPA.id())).thenReturn(Mono.empty());

        client.get().uri(BASE + "/{id}", ROPA.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Category not found");
    }

    @Test
    void findByIdRejectsInvalidId() {
        client.get().uri(BASE + "/not-a-uuid")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Invalid id: not-a-uuid");
    }

    @Test
    void findChildrenReturnsChildren() {
        when(useCase.findChildren(ROPA.id())).thenReturn(Flux.just(CAMISAS));

        client.get().uri(BASE + "/{id}/children", ROPA.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].name").isEqualTo("Camisas");
    }

    @Test
    void findChildrenReturnsNotFound() {
        when(useCase.findChildren(ROPA.id())).thenReturn(Flux.error(new CategoryNotFoundException(ROPA.id())));

        client.get().uri(BASE + "/{id}/children", ROPA.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Category not found: " + ROPA.id());
    }

    @Test
    void updateReturnsUpdatedCategory() {
        when(useCase.update(new Category(CAMISAS.id(), "Camisas", "Todas", null, null, null)))
                .thenReturn(Mono.just(new Category(CAMISAS.id(), "Camisas", "Todas", null, CREATED_AT, UPDATED_AT)));

        client.put().uri(BASE + "/{id}", CAMISAS.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Camisas", "description", "Todas"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.description").isEqualTo("Todas")
                .jsonPath("$.data.parentCategoryId").isEmpty()
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-17T15:30:00.123456Z");
    }

    @Test
    void updateReturnsConflictOnCycle() {
        when(useCase.update(any())).thenReturn(Mono.error(new CategoryCycleException(ROPA.id(), CAMISAS.id())));

        client.put().uri(BASE + "/{id}", ROPA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Ropa", "parentCategoryId", CAMISAS.id()))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Category cannot have itself or a descendant as parent: "
                        + ROPA.id() + " -> " + CAMISAS.id());
    }

    @Test
    void updateRejectsInvalidBody() {
        client.put().uri(BASE + "/{id}", ROPA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "N".repeat(101)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data[0]").isEqualTo("name: must have at most 100 characters");
    }

    @Test
    void deleteReturnsOkWithoutData() {
        when(useCase.delete(CAMISAS.id())).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/{id}", CAMISAS.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data").isEmpty();

        verify(useCase).delete(CAMISAS.id());
    }

    @Test
    void deleteReturnsConflictWhenCategoryHasActiveChildren() {
        when(useCase.delete(ROPA.id())).thenReturn(Mono.error(new CategoryHasActiveChildrenException(ROPA.id())));

        client.delete().uri(BASE + "/{id}", ROPA.id())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Category has active children: " + ROPA.id());
    }

    @Test
    void deleteReturnsConflictWhenCategoryHasActiveProducts() {
        when(useCase.delete(ROPA.id())).thenReturn(Mono.error(new CategoryHasActiveProductsException(ROPA.id())));

        client.delete().uri(BASE + "/{id}", ROPA.id())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Category has active products: " + ROPA.id());
    }
}
