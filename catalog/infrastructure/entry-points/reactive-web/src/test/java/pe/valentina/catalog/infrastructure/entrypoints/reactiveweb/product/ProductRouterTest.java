package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandNotFoundException;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.catalog.domain.model.product.Product;
import pe.valentina.catalog.domain.model.product.ProductType;
import pe.valentina.catalog.domain.model.product.exceptions.DuplicateProductNameException;
import pe.valentina.catalog.domain.model.product.exceptions.DuplicateProductSkuException;
import pe.valentina.catalog.domain.model.product.exceptions.ProductNotFoundException;
import pe.valentina.catalog.domain.model.product.exceptions.ProductSkuChangeNotAllowedException;
import pe.valentina.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import pe.valentina.catalog.domain.usecase.product.ProductUseCase;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.RouterRest;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.BranchHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.BrandHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.WarehouseHandler;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class ProductRouterTest {

    private static final String BASE = "/api/v1/products";
    private static final UUID CATEGORY_ID = UUID.randomUUID();
    private static final UUID UNIT_ID = UUID.randomUUID();
    private static final UUID BRAND_ID = UUID.randomUUID();
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-17T15:30:00.123456Z");
    private static final Product CAMISA = new Product(UUID.randomUUID(), "CAM-001", "Camisa", "Algodón",
            CATEGORY_ID, UNIT_ID, null, null, ProductType.GOOD, CREATED_AT, CREATED_AT);

    private ProductUseCase useCase;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        useCase = mock(ProductUseCase.class);
        ProductHandler handler = new ProductHandler(useCase, Validation.buildDefaultValidatorFactory().getValidator());
        client = WebTestClient.bindToRouterFunction(new RouterRest().routerFunction(
                        mock(UnitOfMeasureHandler.class), mock(CategoryHandler.class), handler,
                        mock(BrandHandler.class), mock(BranchHandler.class),
                        mock(WarehouseHandler.class), new ErrorHandler()))
                .build();
    }

    private static Map<String, Object> body(String sku) {
        Map<String, Object> body = new HashMap<>();
        body.put("sku", sku);
        body.put("name", "Camisa");
        body.put("description", "Algodón");
        body.put("categoryId", CATEGORY_ID);
        body.put("baseUnitOfMeasureId", UNIT_ID);
        body.put("type", "GOOD");
        return body;
    }

    @Test
    void createReturnsCreatedProduct() {
        when(useCase.create("CAM-001", "Camisa", "Algodón", CATEGORY_ID, UNIT_ID, null, ProductType.GOOD))
                .thenReturn(Mono.just(CAMISA));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-001"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.code").isEqualTo(201)
                .jsonPath("$.type").isEqualTo("SUCCESS")
                .jsonPath("$.data.id").isEqualTo(CAMISA.id().toString())
                .jsonPath("$.data.sku").isEqualTo("CAM-001")
                .jsonPath("$.data.name").isEqualTo("Camisa")
                .jsonPath("$.data.displayName").isEqualTo("Camisa")
                .jsonPath("$.data.brandId").isEmpty()
                .jsonPath("$.data.description").isEqualTo("Algodón")
                .jsonPath("$.data.categoryId").isEqualTo(CATEGORY_ID.toString())
                .jsonPath("$.data.baseUnitOfMeasureId").isEqualTo(UNIT_ID.toString())
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.type").isEqualTo("GOOD");
    }

    @Test
    void createWithBrandReturnsDisplayNameWithBrand() {
        Map<String, Object> body = body("ARR-001");
        body.put("name", "Arroz extra 5 kg");
        body.put("brandId", BRAND_ID);
        when(useCase.create("ARR-001", "Arroz extra 5 kg", "Algodón", CATEGORY_ID, UNIT_ID, BRAND_ID,
                ProductType.GOOD))
                .thenReturn(Mono.just(new Product(UUID.randomUUID(), "ARR-001", "Arroz extra 5 kg", null,
                        CATEGORY_ID, UNIT_ID, BRAND_ID, "Costeño", ProductType.GOOD, CREATED_AT, CREATED_AT)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.data.name").isEqualTo("Arroz extra 5 kg")
                .jsonPath("$.data.displayName").isEqualTo("Arroz extra 5 kg Costeño")
                .jsonPath("$.data.brandId").isEqualTo(BRAND_ID.toString());
    }

    @Test
    void createReturnsNotFoundOnMissingBrand() {
        when(useCase.create(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Mono.error(new BrandNotFoundException(BRAND_ID)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-001"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Brand not found: " + BRAND_ID);
    }

    @Test
    void createReturnsConflictOnDuplicateNameAndBrand() {
        when(useCase.create(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Mono.error(new DuplicateProductNameException("Camisa")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-002"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Product name already exists for the same brand: Camisa");
    }

    @Test
    void createRejectsInvalidBody() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("sku", "S".repeat(31), "name", "", "description", "D".repeat(501)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo(400)
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.data[0]").isEqualTo("baseUnitOfMeasureId: must not be null")
                .jsonPath("$.data[1]").isEqualTo("categoryId: must not be null")
                .jsonPath("$.data[2]").isEqualTo("description: must have at most 500 characters")
                .jsonPath("$.data[3]").isEqualTo("name: must not be blank")
                .jsonPath("$.data[4]").isEqualTo("sku: must have at most 30 characters")
                .jsonPath("$.data[5]").isEqualTo("type: must not be null");
    }

    @Test
    void createRejectsMissingBody() {
        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Request body is required");
    }

    @Test
    void createRejectsUnknownType() {
        Map<String, Object> body = body("CAM-001");
        body.put("type", "KIT");

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.type").isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void createReturnsNotFoundOnMissingCategory() {
        when(useCase.create(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Mono.error(new CategoryNotFoundException(CATEGORY_ID)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-001"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("NOT_FOUND")
                .jsonPath("$.data").isEqualTo("Category not found: " + CATEGORY_ID);
    }

    @Test
    void createReturnsNotFoundOnMissingUnitOfMeasure() {
        when(useCase.create(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Mono.error(new UnitOfMeasureNotFoundException(UNIT_ID)));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-001"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Unit of measure not found: " + UNIT_ID);
    }

    @Test
    void createReturnsConflictOnDuplicateSku() {
        when(useCase.create(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Mono.error(new DuplicateProductSkuException("CAM-001")));

        client.post().uri(BASE).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-001"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Product sku already exists: CAM-001");
    }

    @Test
    void findAllReturnsProducts() {
        when(useCase.findAll()).thenReturn(Flux.just(CAMISA));

        client.get().uri(BASE)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].sku").isEqualTo("CAM-001");
    }

    @Test
    void findByIdReturnsProduct() {
        when(useCase.findById(CAMISA.id())).thenReturn(Mono.just(CAMISA));

        client.get().uri(BASE + "/{id}", CAMISA.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.sku").isEqualTo("CAM-001");
    }

    @Test
    void findByIdReturnsNotFound() {
        when(useCase.findById(CAMISA.id())).thenReturn(Mono.empty());

        client.get().uri(BASE + "/{id}", CAMISA.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Product not found");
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
    void findBySkuReturnsProduct() {
        when(useCase.findBySku("cam-001")).thenReturn(Mono.just(CAMISA));

        client.get().uri(BASE + "/sku/cam-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.id").isEqualTo(CAMISA.id().toString());
    }

    @Test
    void findBySkuReturnsNotFound() {
        when(useCase.findBySku("CAM-999")).thenReturn(Mono.empty());

        client.get().uri(BASE + "/sku/CAM-999")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void findByCategoryReturnsProducts() {
        when(useCase.findByCategoryId(CATEGORY_ID)).thenReturn(Flux.just(CAMISA));

        client.get().uri("/api/v1/categories/{id}/products", CATEGORY_ID)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].sku").isEqualTo("CAM-001");
    }

    @Test
    void findByCategoryReturnsNotFound() {
        when(useCase.findByCategoryId(CATEGORY_ID))
                .thenReturn(Flux.error(new CategoryNotFoundException(CATEGORY_ID)));

        client.get().uri("/api/v1/categories/{id}/products", CATEGORY_ID)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Category not found: " + CATEGORY_ID);
    }

    @Test
    void findByBrandReturnsProducts() {
        when(useCase.findByBrandId(BRAND_ID)).thenReturn(Flux.just(CAMISA));

        client.get().uri("/api/v1/brands/{id}/products", BRAND_ID)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.length()").isEqualTo(1)
                .jsonPath("$.data[0].sku").isEqualTo("CAM-001");
    }

    @Test
    void findByBrandReturnsNotFound() {
        when(useCase.findByBrandId(BRAND_ID)).thenReturn(Flux.error(new BrandNotFoundException(BRAND_ID)));

        client.get().uri("/api/v1/brands/{id}/products", BRAND_ID)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Brand not found: " + BRAND_ID);
    }

    @Test
    void updateSendsBrandFromBody() {
        Map<String, Object> body = body("CAM-001");
        body.put("brandId", BRAND_ID);
        when(useCase.update(new Product(CAMISA.id(), "CAM-001", "Camisa", "Algodón", CATEGORY_ID, UNIT_ID,
                BRAND_ID, null, ProductType.GOOD, null, null)))
                .thenReturn(Mono.just(new Product(CAMISA.id(), "CAM-001", "Camisa", "Algodón", CATEGORY_ID, UNIT_ID,
                        BRAND_ID, "Costeño", ProductType.GOOD, CREATED_AT, UPDATED_AT)));

        client.put().uri(BASE + "/{id}", CAMISA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.brandId").isEqualTo(BRAND_ID.toString())
                .jsonPath("$.data.displayName").isEqualTo("Camisa Costeño");
    }

    @Test
    void updateReturnsUpdatedProduct() {
        when(useCase.update(new Product(CAMISA.id(), "CAM-001", "Camisa", "Algodón", CATEGORY_ID, UNIT_ID,
                null, null, ProductType.GOOD, null, null)))
                .thenReturn(Mono.just(new Product(CAMISA.id(), "CAM-001", "Camisa", "Algodón", CATEGORY_ID, UNIT_ID,
                        null, null, ProductType.GOOD, CREATED_AT, UPDATED_AT)));

        client.put().uri(BASE + "/{id}", CAMISA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-001"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data.sku").isEqualTo("CAM-001")
                .jsonPath("$.data.createdAt").isEqualTo("2026-12-01T10:00:00Z")
                .jsonPath("$.data.updatedAt").isEqualTo("2026-12-17T15:30:00.123456Z");
    }

    @Test
    void updateReturnsConflictOnSkuChange() {
        when(useCase.update(any())).thenReturn(Mono.error(new ProductSkuChangeNotAllowedException(CAMISA.id())));

        client.put().uri(BASE + "/{id}", CAMISA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body("CAM-002"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.type").isEqualTo("CONFLICT")
                .jsonPath("$.data").isEqualTo("Product sku cannot be changed: " + CAMISA.id());
    }

    @Test
    void updateRejectsInvalidBody() {
        client.put().uri(BASE + "/{id}", CAMISA.id()).contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("sku", "CAM-001", "name", "N".repeat(201), "categoryId", CATEGORY_ID,
                        "baseUnitOfMeasureId", UNIT_ID, "type", "GOOD"))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.data[0]").isEqualTo("name: must have at most 200 characters");
    }

    @Test
    void deleteReturnsOkWithoutData() {
        when(useCase.delete(CAMISA.id())).thenReturn(Mono.empty());

        client.delete().uri(BASE + "/{id}", CAMISA.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.data").isEmpty();

        verify(useCase).delete(CAMISA.id());
    }

    @Test
    void deleteReturnsNotFound() {
        when(useCase.delete(CAMISA.id())).thenReturn(Mono.error(new ProductNotFoundException(CAMISA.id())));

        client.delete().uri(BASE + "/{id}", CAMISA.id())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.data").isEqualTo("Product not found: " + CAMISA.id());
    }
}
