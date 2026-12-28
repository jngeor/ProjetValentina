package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch;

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
import pe.valentina.catalog.domain.model.branch.Branch;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchCodeChangeNotAllowedException;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchHasActiveWarehousesException;
import pe.valentina.catalog.domain.model.branch.exceptions.BranchNotFoundException;
import pe.valentina.catalog.domain.model.branch.exceptions.DuplicateBranchCodeException;
import pe.valentina.catalog.domain.usecase.branch.BranchUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.RouterRest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.BrandHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.WarehouseHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class BranchRouterTest {

    private static final String BASE = "/api/v1/branches";
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-24T15:30:00.123456Z");
    private static final Branch LIMA = new Branch(UUID.randomUUID(), "SUC-001", "Lima Centro", "Jr. Unión 100",
            CREATED_AT, CREATED_AT);

    private BranchUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(BranchUseCase.class);
        BranchHandler handler = new BranchHandler(useCase, Validation.buildDefaultValidatorFactory().getValidator());
        client = WebTestClient.bindToRouterFunction(new RouterRest().routerFunction(
                        mock(UnitOfMeasureHandler.class), mock(CategoryHandler.class), mock(ProductHandler.class),
                        mock(BrandHandler.class), handler,
                        mock(WarehouseHandler.class), new ErrorHandler()))
                .build();
    }

    @Test
    void createReturnsCreatedBranch() {
        when(useCase.create("SUC-001", "Lima Centro", "Jr. Unión 100")).thenReturn(Mono.just(LIMA));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "SUC-001", "name", "Lima Centro", "address", "Jr. Unión 100"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.code").isEqualTo(201)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(LIMA.id().toString())
                .jsonPath("$.data.code").isEqualTo("SUC-001")
                .jsonPath("$.data.name").isEqualTo("Lima Centro")
                .jsonPath("$.data.address").isEqualTo("Jr. Unión 100")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void createRejectsBlankCodeAndName() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", " ", "name", " "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data[0]").isEqualTo("code: must not be blank")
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
    void createReturnsConflictOnDuplicateCode() {
        when(useCase.create("SUC-001", "Lima Centro", "Jr. Unión 100")).thenReturn(Mono.error(new DuplicateBranchCodeException("SUC-001")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "SUC-001", "name", "Lima Centro", "address", "Jr. Unión 100"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo(409)
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Branch code already exists: SUC-001");
    }

    @Test
    void findAllReturnsBranches() {
        when(useCase.findAll()).thenReturn(Flux.just(LIMA));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].name").isEqualTo("Lima Centro");
    }

    @Test
    void findByIdReturnsBranch() {
        when(useCase.findById(LIMA.id())).thenReturn(Mono.just(LIMA));

        client.get().uri(BASE + "/{id}", LIMA.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.name").isEqualTo("Lima Centro");
    }

    @Test
    void findByIdReturnsNotFound() {
        when(useCase.findById(LIMA.id())).thenReturn(Mono.empty());

        client.get().uri(BASE + "/{id}", LIMA.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo(404)
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Branch not found");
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
    void findByCodeReturnsBranch() {
        when(useCase.findByCode("suc-001")).thenReturn(Mono.just(LIMA));

        client.get().uri(BASE + "/code/suc-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.code").isEqualTo("SUC-001");
    }

    @Test
    void findByCodeReturnsNotFound() {
        when(useCase.findByCode("SUC-999")).thenReturn(Mono.empty());

        client.get().uri(BASE + "/code/SUC-999")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Branch not found");
    }

    @Test
    void updateReturnsUpdatedBranch() {
        when(useCase.update(new Branch(LIMA.id(), "SUC-001", "Lima Norte", null, null, null)))
                .thenReturn(Mono.just(new Branch(LIMA.id(), "SUC-001", "Lima Norte", null, CREATED_AT,
                        UPDATED_AT)));

        client.put().uri(BASE + "/{id}", LIMA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "SUC-001", "name", "Lima Norte"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.name").isEqualTo("Lima Norte")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-24T15:30:00.123456Z");
    }

    @Test
    void updateReturnsNotFound() {
        when(useCase.update(any())).thenReturn(Mono.error(new BranchNotFoundException(LIMA.id())));

        client.put().uri(BASE + "/{id}", LIMA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "SUC-001", "name", "Lima Norte"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Branch not found: " + LIMA.id());
    }

    @Test
    void updateReturnsConflictOnCodeChange() {
        when(useCase.update(any())).thenReturn(Mono.error(new BranchCodeChangeNotAllowedException(LIMA.id())));

        client.put().uri(BASE + "/{id}", LIMA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "SUC-002", "name", "Lima Centro"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Branch code cannot be changed: " + LIMA.id());
    }

    @Test
    void updateRejectsTooLongFields() {
        client.put().uri(BASE + "/{id}", LIMA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "C".repeat(21), "name", "N".repeat(101), "address", "A".repeat(251)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data[0]").isEqualTo("address: must have at most 250 characters")
                .jsonPath("$.data[1]").isEqualTo("code: must have at most 20 characters")
                .jsonPath("$.data[2]").isEqualTo("name: must have at most 100 characters");
    }

    @Test
    void deleteReturnsOkWithoutData() {
        when(useCase.delete(LIMA.id())).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/{id}", LIMA.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data").isEmpty();

        verify(useCase).delete(LIMA.id());
    }

    @Test
    void deleteReturnsNotFound() {
        when(useCase.delete(LIMA.id())).thenReturn(Mono.error(new BranchNotFoundException(LIMA.id())));

        client.delete().uri(BASE + "/{id}", LIMA.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Branch not found: " + LIMA.id());
    }

    @Test
    void deleteReturnsConflictWhenBranchHasActiveWarehouses() {
        when(useCase.delete(LIMA.id())).thenReturn(Mono.error(new BranchHasActiveWarehousesException(LIMA.id())));

        client.delete().uri(BASE + "/{id}", LIMA.id())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Branch has active warehouses: " + LIMA.id());
    }
}
