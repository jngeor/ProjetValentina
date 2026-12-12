package pe.valentina.inventory.catalog.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.valentina.inventory.catalog.domain.model.category.gateways.CategoryRepository;
import pe.valentina.inventory.catalog.domain.model.unitofmeasure.gateways.UnitOfMeasureRepository;
import pe.valentina.inventory.catalog.domain.usecase.category.CategoryUseCase;
import pe.valentina.inventory.catalog.domain.usecase.unitofmeasure.UnitOfMeasureUseCase;

@Configuration
public class UseCaseConfig {

    @Bean
    public UnitOfMeasureUseCase unitOfMeasureUseCase(UnitOfMeasureRepository unitOfMeasureRepository) {
        return new UnitOfMeasureUseCase(unitOfMeasureRepository);
    }

    @Bean
    public CategoryUseCase categoryUseCase(CategoryRepository categoryRepository) {
        return new CategoryUseCase(categoryRepository);
    }
}
