package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb;

import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;

@Configuration
public class RouterRest {

    private static final String UNITS_OF_MEASURE = "/api/v1/units-of-measure";
    private static final String CATEGORIES = "/api/v1/categories";
    private static final String PRODUCTS = "/api/v1/products";

    @Bean
    public RouterFunction<ServerResponse> routerFunction(UnitOfMeasureHandler unitOfMeasureHandler,
                                                         CategoryHandler categoryHandler,
                                                         ProductHandler productHandler,
                                                         ErrorHandler errorHandler) {
        return route()
                .POST(UNITS_OF_MEASURE, unitOfMeasureHandler::create)
                .GET(UNITS_OF_MEASURE, unitOfMeasureHandler::findAll)
                .GET(UNITS_OF_MEASURE + "/code/{code}", unitOfMeasureHandler::findByCode)
                .GET(UNITS_OF_MEASURE + "/{id}", unitOfMeasureHandler::findById)
                .PUT(UNITS_OF_MEASURE + "/{id}", unitOfMeasureHandler::update)
                .DELETE(UNITS_OF_MEASURE + "/{id}", unitOfMeasureHandler::delete)
                .POST(CATEGORIES, categoryHandler::create)
                .GET(CATEGORIES, categoryHandler::findAll)
                .GET(CATEGORIES + "/{id}/children", categoryHandler::findChildren)
                .GET(CATEGORIES + "/{id}/products", productHandler::findByCategory)
                .GET(CATEGORIES + "/{id}", categoryHandler::findById)
                .PUT(CATEGORIES + "/{id}", categoryHandler::update)
                .DELETE(CATEGORIES + "/{id}", categoryHandler::delete)
                .POST(PRODUCTS, productHandler::create)
                .GET(PRODUCTS, productHandler::findAll)
                .GET(PRODUCTS + "/sku/{sku}", productHandler::findBySku)
                .GET(PRODUCTS + "/{id}", productHandler::findById)
                .PUT(PRODUCTS + "/{id}", productHandler::update)
                .DELETE(PRODUCTS + "/{id}", productHandler::delete)
                .onError(Throwable.class, errorHandler::handle)
                .build();
    }
}
