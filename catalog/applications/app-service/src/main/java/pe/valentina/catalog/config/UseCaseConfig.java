package pe.valentina.catalog.config;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.valentina.catalog.domain.model.branch.gateways.BranchRepository;
import pe.valentina.catalog.domain.model.brand.gateways.BrandRepository;
import pe.valentina.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import pe.valentina.catalog.domain.model.warehouse.gateways.WarehouseRepository;
import pe.valentina.catalog.domain.usecase.branch.BranchUseCase;
import pe.valentina.catalog.domain.usecase.brand.BrandUseCase;
import pe.valentina.catalog.domain.usecase.category.CategoryUseCase;
import pe.valentina.catalog.domain.usecase.product.ProductUseCase;
import pe.valentina.catalog.domain.usecase.unitofmeasure.UnitOfMeasureUseCase;
import pe.valentina.catalog.domain.usecase.warehouse.WarehouseUseCase;

@Configuration
public class UseCaseConfig {

    /**
     * Server clock in UTC used to stamp createdAt/updatedAt (ADR 0018). It ticks in microseconds, the precision
     * of PostgreSQL TIMESTAMPTZ, so the dates returned on write match the ones read back later.
     */
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }

    @Bean
    public UnitOfMeasureUseCase unitOfMeasureUseCase(UnitOfMeasureRepository unitOfMeasureRepository,
                                                     ProductRepository productRepository, Clock clock) {
        return new UnitOfMeasureUseCase(unitOfMeasureRepository, productRepository, clock);
    }

    @Bean
    public CategoryUseCase categoryUseCase(CategoryRepository categoryRepository,
                                           ProductRepository productRepository, Clock clock) {
        return new CategoryUseCase(categoryRepository, productRepository, clock);
    }

    @Bean
    public ProductUseCase productUseCase(ProductRepository productRepository, CategoryRepository categoryRepository,
                                         UnitOfMeasureRepository unitOfMeasureRepository,
                                         BrandRepository brandRepository, Clock clock) {
        return new ProductUseCase(productRepository, categoryRepository, unitOfMeasureRepository, brandRepository,
                clock);
    }

    @Bean
    public BrandUseCase brandUseCase(BrandRepository brandRepository, ProductRepository productRepository,
                                     Clock clock) {
        return new BrandUseCase(brandRepository, productRepository, clock);
    }

    @Bean
    public BranchUseCase branchUseCase(BranchRepository branchRepository, WarehouseRepository warehouseRepository,
                                       Clock clock) {
        return new BranchUseCase(branchRepository, warehouseRepository, clock);
    }

    @Bean
    public WarehouseUseCase warehouseUseCase(WarehouseRepository warehouseRepository,
                                             BranchRepository branchRepository, Clock clock) {
        return new WarehouseUseCase(warehouseRepository, branchRepository, clock);
    }
}
