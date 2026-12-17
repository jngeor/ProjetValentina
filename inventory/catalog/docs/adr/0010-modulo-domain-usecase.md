# 0010. Módulo domain/usecase

- Estado: Aceptada
- Fecha: 2026-12-08

## Contexto

`domain/model` solo contiene records e interfaces (ver ADR 0002). Hace falta un lugar para los casos de uso,
que coordinan los gateways del dominio y donde vivirán las reglas de negocio.

## Decisión

- Módulo `domain/usecase`, `artifactId` `usecase`, paquete `pe.valentina.inventory.catalog.domain.usecase`.
  Se registra en el pom padre después de `domain/model`.
- Contiene **todos los casos de uso** de `catalog`, con un subpaquete por clase del dominio (ver ADR 0001):
  `...domain.usecase.unitofmeasure`.
- **Una clase por clase del dominio** con todas sus operaciones, por ejemplo `UnitOfMeasureUseCase`
  (crear, buscar por id, buscar por código, listar, actualizar y borrar).
- **Clase concreta**, sin interfaz. Recibe los gateways por constructor (`@RequiredArgsConstructor` de Lombok).
- **Java puro**: depende solo de `model` (más `reactor-core` y Lombok, heredados del pom padre). No depende de Spring.
  Los casos de uso se registran como beans en `app-service`, en la clase `@Configuration`
  `pe.valentina.inventory.catalog.config.UseCaseConfig`, con un método `@Bean` por caso de uso.
  Esa clase queda excluida de la cobertura (ver ADR 0007).
- Por ahora los casos de uso **solo delegan** en los gateways. Las reglas de negocio (validaciones, errores
  del dominio, ...) se agregan después, decidiéndolas una por una. La primera clase con reglas es
  `CategoryUseCase`: valida la jerarquía de categorías (ver ADR 0016). Con `Product` (ADR 0017) también
  tienen reglas `ProductUseCase` y `UnitOfMeasureUseCase`.
- Un caso de uso puede recibir **gateways de otras clases del dominio** cuando una regla lo requiere
  (por ejemplo, `CategoryUseCase` recibe `ProductRepository` para no borrar categorías con productos).
- **No loguea** (ver ADR 0009).
- Tests **unitarios sin Spring**: JUnit, Mockito, AssertJ y reactor-test, con versiones del BOM de Spring Boot.
  Los gateways se simulan con Mockito.

## Consecuencias

- El dominio sigue libre de frameworks; el cableado queda en la aplicación.
- A diferencia de `domain/model`, este módulo **sí** se mide en la cobertura (ver ADR 0007).
- Los tests son rápidos: no levantan contexto de Spring ni base de datos.
