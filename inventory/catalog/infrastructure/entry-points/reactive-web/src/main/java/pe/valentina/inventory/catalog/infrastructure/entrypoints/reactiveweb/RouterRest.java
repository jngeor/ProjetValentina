package pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb;

import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.response.ErrorHandler;
import pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb.unitofmeasure.UnitOfMeasureHandler;

@Configuration
public class RouterRest {

    private static final String UNITS_OF_MEASURE = "/api/v1/units-of-measure";

    @Bean
    public RouterFunction<ServerResponse> routerFunction(UnitOfMeasureHandler unitOfMeasureHandler,
                                                         ErrorHandler errorHandler) {
        return route()
                .POST(UNITS_OF_MEASURE, unitOfMeasureHandler::create)
                .GET(UNITS_OF_MEASURE, unitOfMeasureHandler::findAll)
                .GET(UNITS_OF_MEASURE + "/code/{code}", unitOfMeasureHandler::findByCode)
                .GET(UNITS_OF_MEASURE + "/{id}", unitOfMeasureHandler::findById)
                .PUT(UNITS_OF_MEASURE + "/{id}", unitOfMeasureHandler::update)
                .DELETE(UNITS_OF_MEASURE + "/{id}", unitOfMeasureHandler::delete)
                .onError(Throwable.class, errorHandler::handle)
                .build();
    }
}
