package pe.valentina.inventory.catalog.config;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.inventory.catalog.domain.model.product.gateways.ProductRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import pe.valentina.inventory.catalog.domain.usecase.category.CategoryUseCase;
import pe.valentina.inventory.catalog.domain.usecase.product.ProductUseCase;
import pe.valentina.inventory.catalog.domain.usecase.unitofmeasure.UnitOfMeasureUseCase;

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
                                         UnitOfMeasureRepository unitOfMeasureRepository, Clock clock) {
        return new ProductUseCase(productRepository, categoryRepository, unitOfMeasureRepository, clock);
    }
}
