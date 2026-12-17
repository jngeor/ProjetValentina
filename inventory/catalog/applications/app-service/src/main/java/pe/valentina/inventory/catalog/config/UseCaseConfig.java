package pe.valentina.inventory.catalog.config;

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

    @Bean
    public UnitOfMeasureUseCase unitOfMeasureUseCase(UnitOfMeasureRepository unitOfMeasureRepository,
                                                     ProductRepository productRepository) {
        return new UnitOfMeasureUseCase(unitOfMeasureRepository, productRepository);
    }

    @Bean
    public CategoryUseCase categoryUseCase(CategoryRepository categoryRepository,
                                           ProductRepository productRepository) {
        return new CategoryUseCase(categoryRepository, productRepository);
    }

    @Bean
    public ProductUseCase productUseCase(ProductRepository productRepository, CategoryRepository categoryRepository,
                                         UnitOfMeasureRepository unitOfMeasureRepository) {
        return new ProductUseCase(productRepository, categoryRepository, unitOfMeasureRepository);
    }
}
