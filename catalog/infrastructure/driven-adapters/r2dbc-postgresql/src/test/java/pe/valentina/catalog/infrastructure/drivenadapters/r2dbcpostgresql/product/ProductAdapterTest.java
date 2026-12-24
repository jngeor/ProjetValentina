package pe.valentina.catalog.infrastructure.drivenadapters.r2dbcpostgresql.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import pe.valentina.catalog.domain.model.brand.Brand;
import pe.valentina.catalog.domain.model.brand.exceptions.BrandNotFoundException;
import pe.valentina.catalog.domain.model.brand.gateways.BrandRepository;
import pe.valentina.catalog.domain.model.category.Category;
import pe.valentina.catalog.domain.model.category.exceptions.CategoryNotFoundException;
import pe.valentina.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.catalog.domain.model.product.Product;
import pe.valentina.catalog.domain.model.product.ProductType;
import pe.valentina.catalog.domain.model.product.exceptions.DuplicateProductNameException;
import pe.valentina.catalog.domain.model.product.exceptions.DuplicateProductSkuException;
import pe.valentina.catalog.domain.model.product.exceptions.ProductNotFoundException;
import pe.valentina.catalog.domain.model.unitofmeasure.UnitOfMeasure;
import pe.valentina.catalog.domain.model.unitofmeasure.exceptions.UnitOfMeasureNotFoundException;
import pe.valentina.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import reactor.test.StepVerifier;

@SpringBootTest
@Testcontainers
class ProductAdapterTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00.123456Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-12-10T08:15:00.654321Z");
    private static final Instant DELETED_AT = Instant.parse("2026-12-17T15:30:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private ProductAdapter adapter;

    @Autowired
    private ProductEntityRepository repository;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UnitOfMeasureRepository units;

    @Autowired
    private BrandRepository brands;

    @Autowired
    private R2dbcEntityTemplate template;

    private Category ropa;
    private Category hogar;
    private UnitOfMeasure und;
    private Brand costeno;
    private Brand paisana;

    @BeforeEach
    void setUp() {
        template.delete(ProductEntity.class).all().block();
        template.getDatabaseClient().sql("DELETE FROM category").then().block();
        template.getDatabaseClient().sql("DELETE FROM unit_of_measure").then().block();
        template.getDatabaseClient().sql("DELETE FROM brand").then().block();
        ropa = categories.create("Ropa", null, null, CREATED_AT).block();
        hogar = categories.create("Hogar", null, null, CREATED_AT).block();
        und = units.create("UND", "Unidad", CREATED_AT).block();
        costeno = brands.create("Costeño", CREATED_AT).block();
        paisana = brands.create("Paisana", CREATED_AT).block();
    }

    private Product createRice(String sku, Brand brand) {
        return adapter.create(sku, "Arroz extra 5 kg", null, ropa.id(), und.id(), brand == null ? null : brand.id(),
                ProductType.GOOD, CREATED_AT).block();
    }

    @Test
    void createWithBrandReturnsBrandName() {
        StepVerifier.create(adapter.create("ARR-001", "Arroz extra 5 kg", null, ropa.id(), und.id(), costeno.id(),
                        ProductType.GOOD, CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.brandId()).isEqualTo(costeno.id());
                    assertThat(created.brandName()).isEqualTo("Costeño");
                })
                .verifyComplete();
    }

    @Test
    void createWithoutBrandLeavesBrandEmpty() {
        StepVerifier.create(adapter.create("ARR-001", "Arroz a granel", null, ropa.id(), und.id(), null,
                        ProductType.GOOD, CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.brandId()).isNull();
                    assertThat(created.brandName()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void createAllowsSameNameWithDifferentBrands() {
        createRice("ARR-001", costeno);

        StepVerifier.create(adapter.create("ARR-002", "ARROZ EXTRA 5 KG", null, ropa.id(), und.id(), paisana.id(),
                        ProductType.GOOD, CREATED_AT))
                .assertNext(created -> assertThat(created.brandName()).isEqualTo("Paisana"))
                .verifyComplete();
    }

    @Test
    void createRejectsSameNameAndBrandIgnoringCase() {
        createRice("ARR-001", costeno);

        StepVerifier.create(adapter.create("ARR-002", "ARROZ EXTRA 5 KG", null, ropa.id(), und.id(), costeno.id(),
                        ProductType.GOOD, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateProductNameException.class)
                        .hasMessage("Product name already exists for the same brand: ARROZ EXTRA 5 KG"))
                .verify();
    }

    @Test
    void createRejectsSameNameWithoutBrand() {
        createRice("ARR-001", null);

        StepVerifier.create(adapter.create("ARR-002", "Arroz extra 5 kg", null, ropa.id(), und.id(), null,
                        ProductType.GOOD, CREATED_AT))
                .expectError(DuplicateProductNameException.class)
                .verify();
    }

    @Test
    void createAllowsNameOfDeactivatedProduct() {
        Product deactivated = createRice("ARR-001", costeno);
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create("ARR-002", "Arroz extra 5 kg", null, ropa.id(), und.id(), costeno.id(),
                        ProductType.GOOD, CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsMissingBrand() {
        UUID brandId = UUID.randomUUID();

        StepVerifier.create(adapter.create("ARR-001", "Arroz extra 5 kg", null, ropa.id(), und.id(), brandId,
                        ProductType.GOOD, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(BrandNotFoundException.class)
                        .hasMessage("Brand not found: " + brandId))
                .verify();
    }

    @Test
    void readsShowTheCurrentBrandName() {
        Product rice = createRice("ARR-001", costeno);
        brands.update(new Brand(costeno.id(), "Costeño Premium", null, UPDATED_AT)).block();

        StepVerifier.create(adapter.findById(rice.id()))
                .assertNext(found -> assertThat(found.brandName()).isEqualTo("Costeño Premium"))
                .verifyComplete();
    }

    @Test
    void findByBrandIdReturnsOnlyActiveProductsOfThatBrand() {
        Product costenoRice = createRice("ARR-001", costeno);
        createRice("ARR-002", paisana);
        Product deactivated = adapter.create("ARR-003", "Arroz integral", null, ropa.id(), und.id(), costeno.id(),
                ProductType.GOOD, CREATED_AT).block();
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findByBrandId(costeno.id()))
                .expectNext(costenoRice)
                .verifyComplete();
    }

    @Test
    void existsByBrandIdCountsOnlyActiveProducts() {
        Product rice = createRice("ARR-001", costeno);

        StepVerifier.create(adapter.existsByBrandId(costeno.id())).expectNext(true).verifyComplete();
        StepVerifier.create(adapter.existsByBrandId(paisana.id())).expectNext(false).verifyComplete();

        adapter.delete(rice.id(), DELETED_AT).block();
        StepVerifier.create(adapter.existsByBrandId(costeno.id())).expectNext(false).verifyComplete();
    }

    @Test
    void updateChangesAndRemovesBrand() {
        Product rice = createRice("ARR-001", costeno);

        StepVerifier.create(adapter.update(new Product(rice.id(), "ARR-001", "Arroz extra 5 kg", null, ropa.id(),
                        und.id(), paisana.id(), null, ProductType.GOOD, null, UPDATED_AT)))
                .assertNext(updated -> assertThat(updated.brandName()).isEqualTo("Paisana"))
                .verifyComplete();

        StepVerifier.create(adapter.update(new Product(rice.id(), "ARR-001", "Arroz extra 5 kg", null, ropa.id(),
                        und.id(), null, null, ProductType.GOOD, null, UPDATED_AT)))
                .assertNext(updated -> {
                    assertThat(updated.brandId()).isNull();
                    assertThat(updated.brandName()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void updateRejectsSameNameAndBrand() {
        createRice("ARR-001", costeno);
        Product other = createRice("ARR-002", paisana);

        StepVerifier.create(adapter.update(new Product(other.id(), "ARR-002", "Arroz extra 5 kg", null, ropa.id(),
                        und.id(), costeno.id(), null, ProductType.GOOD, null, UPDATED_AT)))
                .expectError(DuplicateProductNameException.class)
                .verify();
    }

    @Test
    void updateRejectsMissingBrand() {
        Product rice = createRice("ARR-001", costeno);
        UUID brandId = UUID.randomUUID();

        StepVerifier.create(adapter.update(new Product(rice.id(), "ARR-001", "Arroz extra 5 kg", null, ropa.id(),
                        und.id(), brandId, null, ProductType.GOOD, null, UPDATED_AT)))
                .expectError(BrandNotFoundException.class)
                .verify();
    }

    @Test
    void createGeneratesIdAndPersistsAsActiveWithAuditDates() {
        StepVerifier.create(adapter.create("CAM-001", "Camisa blanca", "Algodón", ropa.id(), und.id(),
                        null, ProductType.GOOD, CREATED_AT))
                .assertNext(created -> {
                    assertThat(created.id()).isNotNull();
                    assertThat(created.id().version()).isEqualTo(4);
                    assertThat(created.sku()).isEqualTo("CAM-001");
                    assertThat(created.name()).isEqualTo("Camisa blanca");
                    assertThat(created.description()).isEqualTo("Algodón");
                    assertThat(created.categoryId()).isEqualTo(ropa.id());
                    assertThat(created.baseUnitOfMeasureId()).isEqualTo(und.id());
                    assertThat(created.type()).isEqualTo(ProductType.GOOD);
                    assertThat(created.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(created.updatedAt()).isEqualTo(CREATED_AT);
                })
                .verifyComplete();

        StepVerifier.create(repository.findAll())
                .assertNext(entity -> {
                    assertThat(entity.active()).isTrue();
                    assertThat(entity.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(entity.updatedAt()).isEqualTo(CREATED_AT);
                })
                .verifyComplete();
    }

    @Test
    void createRejectsDuplicateActiveSkuIgnoringCase() {
        adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(), null, ProductType.GOOD, CREATED_AT).block();

        StepVerifier.create(adapter.create("cam-001", "Otra", null, ropa.id(), und.id(), null, ProductType.GOOD,
                        CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(DuplicateProductSkuException.class)
                        .hasMessage("Product sku already exists: cam-001"))
                .verify();
    }

    @Test
    void createAllowsSkuOfDeactivatedProduct() {
        Product deactivated = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        adapter.delete(deactivated.id(), DELETED_AT).block();

        StepVerifier.create(adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                        null, ProductType.GOOD, CREATED_AT))
                .assertNext(created -> assertThat(created.id()).isNotEqualTo(deactivated.id()))
                .verifyComplete();
    }

    @Test
    void createRejectsMissingCategory() {
        UUID categoryId = UUID.randomUUID();

        StepVerifier.create(adapter.create("CAM-001", "Camisa", null, categoryId, und.id(),
                        null, ProductType.GOOD, CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(CategoryNotFoundException.class)
                        .hasMessage("Category not found: " + categoryId))
                .verify();
    }

    @Test
    void createRejectsMissingUnitOfMeasure() {
        UUID unitId = UUID.randomUUID();

        StepVerifier.create(adapter.create("CAM-001", "Camisa", null, ropa.id(), unitId, null, ProductType.GOOD,
                        CREATED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(UnitOfMeasureNotFoundException.class)
                        .hasMessage("Unit of measure not found: " + unitId))
                .verify();
    }

    @Test
    void findByIdReturnsActiveProduct() {
        Product created = adapter.create("SRV-001", "Instalación", null, hogar.id(), und.id(),
                null, ProductType.SERVICE, CREATED_AT).block();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findByIdIgnoresMissingProduct() {
        StepVerifier.create(adapter.findById(UUID.randomUUID()))
                .verifyComplete();
    }

    @Test
    void findBySkuIgnoresCase() {
        Product created = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();

        StepVerifier.create(adapter.findBySku("cam-001"))
                .expectNext(created)
                .verifyComplete();
    }

    @Test
    void findBySkuIgnoresDeactivatedProduct() {
        Product created = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findBySku("CAM-001"))
                .verifyComplete();
    }

    @Test
    void findAllReturnsOnlyActiveProducts() {
        Product camisa = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        Product mesa = adapter.create("MES-001", "Mesa", null, hogar.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        adapter.delete(mesa.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findAll())
                .expectNext(camisa)
                .verifyComplete();
    }

    @Test
    void findByCategoryIdReturnsOnlyActiveProductsOfThatCategory() {
        Product camisa = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        Product polo = adapter.create("POL-001", "Polo", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        adapter.create("MES-001", "Mesa", null, hogar.id(), und.id(), null, ProductType.GOOD, CREATED_AT).block();
        adapter.delete(polo.id(), DELETED_AT).block();

        StepVerifier.create(adapter.findByCategoryId(ropa.id()))
                .expectNext(camisa)
                .verifyComplete();
    }

    @Test
    void existsByCategoryIdCountsOnlyActiveProducts() {
        Product camisa = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();

        StepVerifier.create(adapter.existsByCategoryId(ropa.id())).expectNext(true).verifyComplete();
        StepVerifier.create(adapter.existsByCategoryId(hogar.id())).expectNext(false).verifyComplete();

        adapter.delete(camisa.id(), DELETED_AT).block();
        StepVerifier.create(adapter.existsByCategoryId(ropa.id())).expectNext(false).verifyComplete();
    }

    @Test
    void existsByBaseUnitOfMeasureIdCountsOnlyActiveProducts() {
        Product camisa = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();

        StepVerifier.create(adapter.existsByBaseUnitOfMeasureId(und.id())).expectNext(true).verifyComplete();

        adapter.delete(camisa.id(), DELETED_AT).block();
        StepVerifier.create(adapter.existsByBaseUnitOfMeasureId(und.id())).expectNext(false).verifyComplete();
    }

    @Test
    void updateChangesNameDescriptionAndCategoryKeepingCreatedAt() {
        Product created = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        Product changed = new Product(created.id(), "CAM-001", "Camisa blanca", "Algodón", hogar.id(), und.id(),
                null, null, ProductType.GOOD, null, UPDATED_AT);
        Product expected = new Product(created.id(), "CAM-001", "Camisa blanca", "Algodón", hogar.id(), und.id(),
                null, null, ProductType.GOOD, CREATED_AT, UPDATED_AT);

        StepVerifier.create(adapter.update(changed))
                .expectNext(expected)
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void updateRejectsMissingCategory() {
        Product created = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        UUID categoryId = UUID.randomUUID();

        StepVerifier.create(adapter.update(new Product(created.id(), "CAM-001", "Camisa", null, categoryId,
                        und.id(), null, null, ProductType.GOOD, null, UPDATED_AT)))
                .expectError(CategoryNotFoundException.class)
                .verify();
    }

    @Test
    void updateFailsForInactiveProduct() {
        Product created = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();
        adapter.delete(created.id(), DELETED_AT).block();

        StepVerifier.create(adapter.update(created))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ProductNotFoundException.class)
                        .hasMessage("Product not found: " + created.id()))
                .verify();
    }

    @Test
    void deleteDeactivatesProductWithoutRemovingRowAndStampsUpdatedAt() {
        Product created = adapter.create("CAM-001", "Camisa", null, ropa.id(), und.id(),
                null, ProductType.GOOD, CREATED_AT).block();

        StepVerifier.create(adapter.delete(created.id(), DELETED_AT))
                .verifyComplete();

        StepVerifier.create(adapter.findById(created.id()))
                .verifyComplete();
        StepVerifier.create(repository.findById(created.id()))
                .assertNext(entity -> {
                    assertThat(entity.active()).isFalse();
                    assertThat(entity.createdAt()).isEqualTo(CREATED_AT);
                    assertThat(entity.updatedAt()).isEqualTo(DELETED_AT);
                })
                .verifyComplete();
    }

    @Test
    void deleteFailsForMissingProduct() {
        UUID id = UUID.randomUUID();

        StepVerifier.create(adapter.delete(id, DELETED_AT))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ProductNotFoundException.class)
                        .hasMessage("Product not found: " + id))
                .verify();
    }
}
