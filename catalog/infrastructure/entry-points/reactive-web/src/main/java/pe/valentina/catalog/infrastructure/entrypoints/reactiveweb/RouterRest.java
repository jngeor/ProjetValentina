package pe.valentina.catalog.infrastructure.entrypoints.reactiveweb;

import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.branch.BranchHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.brand.BrandHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.category.CategoryHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.product.ProductHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;
import pe.valentina.catalog.infrastructure.entrypoints.reactiveweb.warehouse.WarehouseHandler;

@Configuration
public class RouterRest {

    private static final String UNITS_OF_MEASURE = "/api/v1/units-of-measure";
    private static final String CATEGORIES = "/api/v1/categories";
    private static final String PRODUCTS = "/api/v1/products";
    private static final String BRANDS = "/api/v1/brands";
    private static final String BRANCHES = "/api/v1/branches";
    private static final String WAREHOUSES = "/api/v1/warehouses";

    @Bean
    public RouterFunction<ServerResponse> routerFunction(UnitOfMeasureHandler unitOfMeasureHandler,
                                                         CategoryHandler categoryHandler,
                                                         ProductHandler productHandler,
                                                         BrandHandler brandHandler,
                                                         BranchHandler branchHandler,
                                                         WarehouseHandler warehouseHandler,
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
                .POST(BRANDS, brandHandler::create)
                .GET(BRANDS, brandHandler::findAll)
                .GET(BRANDS + "/{id}/products", productHandler::findByBrand)
                .GET(BRANDS + "/{id}", brandHandler::findById)
                .PUT(BRANDS + "/{id}", brandHandler::update)
                .DELETE(BRANDS + "/{id}", brandHandler::delete)
                .POST(BRANCHES, branchHandler::create)
                .GET(BRANCHES, branchHandler::findAll)
                .GET(BRANCHES + "/code/{code}", branchHandler::findByCode)
                .GET(BRANCHES + "/{id}/warehouses", warehouseHandler::findByBranch)
                .GET(BRANCHES + "/{id}", branchHandler::findById)
                .PUT(BRANCHES + "/{id}", branchHandler::update)
                .DELETE(BRANCHES + "/{id}", branchHandler::delete)
                .POST(WAREHOUSES, warehouseHandler::create)
                .GET(WAREHOUSES, warehouseHandler::findAll)
                .GET(WAREHOUSES + "/code/{code}", warehouseHandler::findByCode)
                .GET(WAREHOUSES + "/{id}", warehouseHandler::findById)
                .PUT(WAREHOUSES + "/{id}", warehouseHandler::update)
                .DELETE(WAREHOUSES + "/{id}", warehouseHandler::delete)
                .onError(Throwable.class, errorHandler::handle)
                .build();
    }
}
