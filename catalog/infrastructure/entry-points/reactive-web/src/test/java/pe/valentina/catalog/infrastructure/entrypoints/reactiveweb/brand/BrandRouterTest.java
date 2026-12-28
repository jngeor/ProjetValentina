package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand;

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
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandHasActiveProductsException;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandNotFoundException;
import pe.valentina.catalog.domain.model.brand.exceptions.DuplicateBrandNameException;
import pe.valentina.catalog.domain.usecase.brand.BrandUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.RouterRest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.BranchHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.WarehouseHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class BrandRouterTest {

    private static final String BASE = "/api/v1/brands";
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-24T15:30:00.123456Z");
    private static final Brand COSTENO = new Brand(UUID.randomUUID(), "Costeño", CREATED_AT, CREATED_AT);

    private BrandUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(BrandUseCase.class);
        BrandHandler handler = new BrandHandler(useCase, Validation.buildDefaultValidatorFactory().getValidator());
        client = WebTestClient.bindToRouterFunction(new RouterRest().routerFunction(
                        mock(UnitOfMeasureHandler.class), mock(CategoryHandler.class), mock(ProductHandler.class),
                        handler, mock(BranchHandler.class),
                        mock(WarehouseHandler.class), new ErrorHandler()))
                .build();
    }

    @Test
    void createReturnsCreatedBrand() {
        when(useCase.create("Costeño")).thenReturn(Mono.just(COSTENO));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Costeño"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.code").isEqualTo(201)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(COSTENO.id().toString())
                .jsonPath("$.data.name").isEqualTo("Costeño")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void createRejectsBlankName() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", " "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data[0]").isEqualTo("name: must not be blank");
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
    void createReturnsConflictOnDuplicateName() {
        when(useCase.create("Costeño")).thenReturn(Mono.error(new DuplicateBrandNameException("Costeño")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Costeño"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo(409)
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Brand name already exists: Costeño");
    }

    @Test
    void findAllReturnsBrands() {
        when(useCase.findAll()).thenReturn(Flux.just(COSTENO));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].name").isEqualTo("Costeño");
    }

    @Test
    void findByIdReturnsBrand() {
        when(useCase.findById(COSTENO.id())).thenReturn(Mono.just(COSTENO));

        client.get().uri(BASE + "/{id}", COSTENO.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.name").isEqualTo("Costeño");
    }

    @Test
    void findByIdReturnsNotFound() {
        when(useCase.findById(COSTENO.id())).thenReturn(Mono.empty());

        client.get().uri(BASE + "/{id}", COSTENO.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo(404)
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Brand not found");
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
    void updateReturnsUpdatedBrand() {
        when(useCase.update(new Brand(COSTENO.id(), "Costeño Premium", null, null)))
                .thenReturn(Mono.just(new Brand(COSTENO.id(), "Costeño Premium", CREATED_AT, UPDATED_AT)));

        client.put().uri(BASE + "/{id}", COSTENO.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Costeño Premium"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.data.name").isEqualTo("Costeño Premium")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-24T15:30:00.123456Z");
    }

    @Test
    void updateReturnsNotFound() {
        when(useCase.update(any())).thenReturn(Mono.error(new BrandNotFoundException(COSTENO.id())));

        client.put().uri(BASE + "/{id}", COSTENO.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "Costeño Premium"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Brand not found: " + COSTENO.id());
    }

    @Test
    void updateRejectsTooLongName() {
        client.put().uri(BASE + "/{id}", COSTENO.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("name", "N".repeat(101)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data[0]").isEqualTo("name: must have at most 100 characters");
    }

    @Test
    void deleteReturnsOkWithoutData() {
        when(useCase.delete(COSTENO.id())).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/{id}", COSTENO.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo(200)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data").isEmpty();

        verify(useCase).delete(COSTENO.id());
    }

    @Test
    void deleteReturnsNotFound() {
        when(useCase.delete(COSTENO.id())).thenReturn(Mono.error(new BrandNotFoundException(COSTENO.id())));

        client.delete().uri(BASE + "/{id}", COSTENO.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Brand not found: " + COSTENO.id());
    }

    @Test
    void deleteReturnsConflictWhenBrandHasActiveProducts() {
        when(useCase.delete(COSTENO.id())).thenReturn(Mono.error(new BrandHasActiveProductsException(COSTENO.id())));

        client.delete().uri(BASE + "/{id}", COSTENO.id())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Brand has active products: " + COSTENO.id());
    }
}
