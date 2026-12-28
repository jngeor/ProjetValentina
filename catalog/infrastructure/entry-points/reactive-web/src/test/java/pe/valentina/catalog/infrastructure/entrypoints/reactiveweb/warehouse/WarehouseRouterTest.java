package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.Warehouse;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseCodeChangeNotAllowedException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.WarehouseNotFoundException;
import pe.valentina.catalog.domain.model.warehouse.exceptions.DuplicateWarehouseCodeException;
import pe.valentina.catalog.domain.usecase.warehouse.WarehouseUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.RouterRest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.BranchHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.BrandHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class WarehouseRouterTest {

    private static final String BASE = "/api/v1/warehouses";
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-24T15:30:00.123456Z");
    private static final UUID BRANCH_ID = UUID.randomUUID();
    private static final Warehouse PRINCIPAL = new Warehouse(UUID.randomUUID(), BRANCH_ID, "ALM-001", "Principal",
            "Jr. Unión 100",
            CREATED_AT, CREATED_AT);

    private WarehouseUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(WarehouseUseCase.class);
        WarehouseHandler handler = new WarehouseHandler(useCase,
                Validation.buildDefaultValidatorFactory().getValidator());
        client = WebTestClient.bindToRouterFunction(new RouterRest().routerFunction(
                        mock(UnitOfMeasureHandler.class), mock(CategoryHandler.class), mock(ProductHandler.class),
                        mock(BrandHandler.class), mock(BranchHandler.class), handler, new ErrorHandler()))
                .build();
    }

    @Test
    void createReturnsCreatedWarehouse() {
        when(useCase.create(BRANCH_ID, "ALM-001", "Principal", "Jr. Unión 100")).thenReturn(Mono.just(PRINCIPAL));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "ALM-001", "name", "Principal", "address",
                        "Jr. Unión 100"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.code").isEqualTo(201)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(PRINCIPAL.id().toString())
                .jsonPath("$.data.branchId").isEqualTo(BRANCH_ID.toString())
                .jsonPath("$.data.code").isEqualTo("ALM-001")
                .jsonPath("$.data.name").isEqualTo("Principal")
                .jsonPath("$.data.address").isEqualTo("Jr. Unión 100")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void createRejectsMissingBranchIdAndBlankFields() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", " ", "name", " "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data[0]").isEqualTo("branchId: must not be null")
                .jsonPath("$.data[1]").isEqualTo("code: must not be blank")
                .jsonPath("$.data[2]").isEqualTo("name: must not be blank");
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
    void createReturnsConflictOnDuplicateCode() {
        when(useCase.create(BRANCH_ID, "ALM-001", "Principal", "Jr. Unión 100"))
                .thenReturn(Mono.error(new DuplicateWarehouseCodeException("ALM-001")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "ALM-001", "name", "Principal", "address",
                        "Jr. Unión 100"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo(409)
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Warehouse code already exists: ALM-001");
    }

    @Test
    void findAllReturnsWarehouses() {
        when(useCase.findAll()).thenReturn(Flux.just(PRINCIPAL));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].name").isEqualTo("Principal");
    }

    @Test
    void findByIdReturnsWarehouse() {
        when(useCase.findById(PRINCIPAL.id())).thenReturn(Mono.just(PRINCIPAL));

        client.get().uri(BASE + "/{id}", PRINCIPAL.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.name").isEqualTo("Principal");
    }

    @Test
    void findByIdReturnsNotFound() {
        when(useCase.findById(PRINCIPAL.id())).thenReturn(Mono.empty());

        client.get().uri(BASE + "/{id}", PRINCIPAL.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo(404)
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Warehouse not found");
    }

    @Test
    void findByIdRejectsInvalidId() {
        client.get().uri(BASE + "/not-a-uuid")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data").isEqualTo("Invalid id: not-a-uuid");
    }

    @Test
    void findByCodeReturnsWarehouse() {
        when(useCase.findByCode("alm-001")).thenReturn(Mono.just(PRINCIPAL));

        client.get().uri(BASE + "/code/alm-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.code").isEqualTo("ALM-001");
    }

    @Test
    void findByCodeReturnsNotFound() {
        when(useCase.findByCode("ALM-999")).thenReturn(Mono.empty());

        client.get().uri(BASE + "/code/ALM-999")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Warehouse not found");
    }

    @Test
    void createReturnsNotFoundWhenBranchDoesNotExist() {
        when(useCase.create(BRANCH_ID, "ALM-001", "Principal", null))
                .thenReturn(Mono.error(new BranchNotFoundException(BRANCH_ID)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "ALM-001", "name", "Principal"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Branch not found: " + BRANCH_ID);
    }

    @Test
    void findByBranchReturnsWarehouses() {
        when(useCase.findByBranchId(BRANCH_ID)).thenReturn(Flux.just(PRINCIPAL));

        client.get().uri("/api/v1/branches/{id}/warehouses", BRANCH_ID)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].id").isEqualTo(PRINCIPAL.id().toString());
    }

    @Test
    void findByBranchReturnsNotFoundWhenBranchDoesNotExist() {
        when(useCase.findByBranchId(BRANCH_ID)).thenReturn(Flux.error(new BranchNotFoundException(BRANCH_ID)));

        client.get().uri("/api/v1/branches/{id}/warehouses", BRANCH_ID)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Branch not found: " + BRANCH_ID);
    }

    @Test
    void updateReturnsUpdatedWarehouse() {
        when(useCase.update(new Warehouse(PRINCIPAL.id(), BRANCH_ID, "ALM-001", "Central", null, null, null)))
                .thenReturn(Mono.just(new Warehouse(PRINCIPAL.id(), BRANCH_ID, "ALM-001", "Central", null, CREATED_AT,
                        UPDATED_AT)));

        client.put().uri(BASE + "/{id}", PRINCIPAL.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "ALM-001", "name", "Central"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.name").isEqualTo("Central")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-24T15:30:00.123456Z");
    }

    @Test
    void updateReturnsNotFound() {
        when(useCase.update(any())).thenReturn(Mono.error(new WarehouseNotFoundException(PRINCIPAL.id())));

        client.put().uri(BASE + "/{id}", PRINCIPAL.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "ALM-001", "name", "Central"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Warehouse not found: " + PRINCIPAL.id());
    }

    @Test
    void updateReturnsConflictOnCodeChange() {
        when(useCase.update(any())).thenReturn(Mono.error(new WarehouseCodeChangeNotAllowedException(PRINCIPAL.id())));

        client.put().uri(BASE + "/{id}", PRINCIPAL.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "ALM-002", "name", "Principal"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Warehouse code cannot be changed: " + PRINCIPAL.id());
    }

    @Test
    void updateRejectsTooLongFields() {
        client.put().uri(BASE + "/{id}", PRINCIPAL.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("branchId", BRANCH_ID, "code", "C".repeat(21), "name", "N".repeat(101), "address",
                        "A".repeat(251)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data[0]").isEqualTo("address: must have at most 250 characters")
                .jsonPath("$.data[1]").isEqualTo("code: must have at most 20 characters")
                .jsonPath("$.data[2]").isEqualTo("name: must have at most 100 characters");
    }

    @Test
    void deleteReturnsOkWithoutData() {
        when(useCase.delete(PRINCIPAL.id())).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/{id}", PRINCIPAL.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data").isEmpty();

        verify(useCase).delete(PRINCIPAL.id());
    }

    @Test
    void deleteReturnsNotFound() {
        when(useCase.delete(PRINCIPAL.id())).thenReturn(Mono.error(new WarehouseNotFoundException(PRINCIPAL.id())));

        client.delete().uri(BASE + "/{id}", PRINCIPAL.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Warehouse not found: " + PRINCIPAL.id());
    }
}
