package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure;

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
import pe.valentina.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.catalog.domain.model.unitofmeasure.exceptions.DuplicateUnitOfMeasureCodeException;
import pe.valentina.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureHasActiveProductsException;
import pe.valentina.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import pe.valentina.catalog.domain.usecase.unitofmeasure.UnitOfMeasureUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.RouterRest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.BranchHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.BrandHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.WarehouseHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class UnitOfMeasureRouterTest {

    private static final String BASE = "/api/v1/units-of-measure";
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-17T15:30:00.123456Z");
    private static final UnitOfMeasure KG =
            new UnitOfMeasure(UUID.randomUUID(), "KG", "Kilogramo", CREATED_AT, CREATED_AT);

    private UnitOfMeasureUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(UnitOfMeasureUseCase.class);
        UnitOfMeasureHandler handler = new UnitOfMeasureHandler(
                useCase, Validation.buildDefaultValidatorFactory().getValidator());
        client = WebTestClient.bindToRouterFunction(new RouterRest().routerFunction(
                        handler, mock(CategoryHandler.class), mock(ProductHandler.class), mock(BrandHandler.class),
                        mock(BranchHandler.class),
                        mock(WarehouseHandler.class), new ErrorHandler()))
                .build();
    }

    @Test
    void createReturnsCreatedUnit() {
        when(useCase.create("KG", "Kilogramo")).thenReturn(Mono.just(KG));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "KG", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.code").isEqualTo(201)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(KG.id().toString())
                .jsonPath("$.data.code").isEqualTo("KG")
                .jsonPath("$.data.name").isEqualTo("Kilogramo")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void createRejectsInvalidBody() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "", "name", "N".repeat(101)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data[0]").isEqualTo("code: must not be blank")
                .jsonPath("$.data[1]").isEqualTo("name: must have at most 100 characters");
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
    void createRejectsMalformedBody() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{not json")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void createReturnsConflictOnDuplicateCode() {
        when(useCase.create("KG", "Kilogramo"))
                .thenReturn(Mono.error(new DuplicateUnitOfMeasureCodeException("KG")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "KG", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo(409)
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Unit of measure code already exists: KG");
    }

    @Test
    void unexpectedErrorReturnsInternalError() {
        when(useCase.findAll()).thenReturn(Flux.error(new IllegalStateException("boom")));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().is5xxServerError()
                .expectBody()
                .jsonPath("$.code").isEqualTo(500)
                .jsonPath("$.type").isEqualTo("INTERNAL_ERROR")
                .jsonPath("$.data").isEqualTo("Unexpected error");
    }

    @Test
    void findAllReturnsUnits() {
        when(useCase.findAll()).thenReturn(Flux.just(KG));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].code").isEqualTo("KG");
    }

    @Test
    void findByIdReturnsUnit() {
        when(useCase.findById(KG.id())).thenReturn(Mono.just(KG));

        client.get().uri(BASE + "/{id}", KG.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.code").isEqualTo("KG");
    }

    @Test
    void findByIdReturnsNotFound() {
        when(useCase.findById(KG.id())).thenReturn(Mono.empty());

        client.get().uri(BASE + "/{id}", KG.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo(404)
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Unit of measure not found");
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
    void findByCodeReturnsUnit() {
        when(useCase.findByCode("KG")).thenReturn(Mono.just(KG));

        client.get().uri(BASE + "/code/KG")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.id").isEqualTo(KG.id().toString());
    }

    @Test
    void findByCodeReturnsNotFound() {
        when(useCase.findByCode("KG")).thenReturn(Mono.empty());

        client.get().uri(BASE + "/code/KG")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void updateReturnsUpdatedUnit() {
        when(useCase.update(new UnitOfMeasure(KG.id(), "KGM", "Kilogramo", null, null)))
                .thenReturn(Mono.just(new UnitOfMeasure(KG.id(), "KGM", "Kilogramo", CREATED_AT, UPDATED_AT)));

        client.put().uri(BASE + "/{id}", KG.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "KGM", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.code").isEqualTo("KGM")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-17T15:30:00.123456Z");
    }

    @Test
    void updateReturnsNotFound() {
        when(useCase.update(any())).thenReturn(Mono.error(new UnitOfMeasureNotFoundException(KG.id())));

        client.put().uri(BASE + "/{id}", KG.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "KGM", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo(404)
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Unit of measure not found: " + KG.id());
    }

    @Test
    void updateReturnsConflictOnDuplicateCode() {
        when(useCase.update(any())).thenReturn(Mono.error(new DuplicateUnitOfMeasureCodeException("KGM")));

        client.put().uri(BASE + "/{id}", KG.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "KGM", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Unit of measure code already exists: KGM");
    }

    @Test
    void updateRejectsInvalidBody() {
        client.put().uri(BASE + "/{id}", KG.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("code", "ABCDEFGHIJK", "name", "Kilogramo"))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data[0]").isEqualTo("code: must have at most 10 characters");
    }

    @Test
    void deleteReturnsOkWithoutData() {
        when(useCase.delete(KG.id())).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/{id}", KG.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data").isEmpty();

        verify(useCase).delete(KG.id());
    }

    @Test
    void deleteReturnsNotFound() {
        when(useCase.delete(KG.id())).thenReturn(Mono.error(new UnitOfMeasureNotFoundException(KG.id())));

        client.delete().uri(BASE + "/{id}", KG.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo(404)
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Unit of measure not found: " + KG.id());
    }

    @Test
    void deleteReturnsConflictWhenUnitHasActiveProducts() {
        when(useCase.delete(KG.id())).thenReturn(Mono.error(new UnitOfMeasureHasActiveProductsException(KG.id())));

        client.delete().uri(BASE + "/{id}", KG.id())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Unit of measure has active products: " + KG.id());
    }
}
