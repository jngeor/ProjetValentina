# 0011. Punto de entrada reactive-web

- Estado: Aceptada
- Fecha: 2026-12-08

## Contexto

Los casos de uso (ver ADR 0010) necesitan exponerse por HTTP. Hay que definir el estilo de la API,
el formato de entrada y salida, y cómo se manejan los errores.

## Decisión

### Módulo

- `infrastructure/entry-points/reactive-web`, `artifactId` `reactive-web`,
  paquete `pe.valentina.inventory.catalog.infrastructure.entrypoints.reactiveweb`.
- Depende de `usecase`, `spring-boot-starter-webflux` y `spring-boot-starter-validation`.
  `app-service` depende de este módulo.

### Estilo: handlers, no controllers

- **Endpoints funcionales de WebFlux**: handlers + `RouterFunction`, sin `@RestController`.
- Un único **`RouterRest`** en la raíz del paquete, con todas las rutas.
- Un **paquete por clase del dominio**, con su handler y sus DTOs:

```
...entrypoints.reactiveweb
├── RouterRest
├── response/          ApiResponse, ResponseType, Responses, ErrorHandler
└── unitofmeasure/
    ├── UnitOfMeasureHandler
    └── dto/           UnitOfMeasureRequest, UnitOfMeasureResponse
```

### Rutas de UnitOfMeasure

| Método | Ruta                                   | Uso               | Éxito |
|--------|----------------------------------------|-------------------|-------|
| POST   | `/api/v1/units-of-measure`             | Crear             | 201   |
| GET    | `/api/v1/units-of-measure`             | Listar            | 200   |
| GET    | `/api/v1/units-of-measure/{id}`        | Buscar por id     | 200   |
| GET    | `/api/v1/units-of-measure/code/{code}` | Buscar por código | 200   |
| PUT    | `/api/v1/units-of-measure/{id}`        | Actualizar        | 200   |
| DELETE | `/api/v1/units-of-measure/{id}`        | Borrar            | 200, con `data: null`; 404 si no existe |

- El borrado responde 200 y no 204, porque 204 no lleva cuerpo y rompería la respuesta estándar.
- Las rutas de `Category` están en el ADR 0016 y las de `Product` en el ADR 0017.

### DTOs

- Clases con Lombok: `@Data @Builder @NoArgsConstructor @AllArgsConstructor` (ver ADR 0008).
- **Entrada**: un único DTO por clase del dominio para crear y actualizar (`UnitOfMeasureRequest(code, name)`).
- **Salida**: un DTO propio (`UnitOfMeasureResponse(id, code, name)`); el record del dominio no se expone.
- **Validación** con Bean Validation en el DTO de entrada, ejecutada desde el handler.
  Límites iguales a las columnas de la tabla: `code` ≤ 10 y `name` ≤ 100 caracteres, ambos obligatorios.
  Los mensajes se escriben explícitos y en inglés, para no depender del idioma del servidor.

### Respuesta estándar

Todas las respuestas usan `ApiResponse<T>` con `code`, `type` y `data`:

| Caso  | `code`                                   | `type`                                                        | `data`                   |
|-------|------------------------------------------|---------------------------------------------------------------|--------------------------|
| Éxito | Estado HTTP (`200`, `201`)               | `SUCCESS`                                                     | El objeto de salida      |
| Error | Estado HTTP (`400`, `404`, `409`, `500`) | `VALIDATION_ERROR`, `NOT_FOUND`, `CONFLICT`, `INTERNAL_ERROR` | La explicación del error |

- El estado HTTP real coincide siempre con `code`.
- La explicación del error es un texto, salvo en las validaciones del cuerpo, donde es la lista de mensajes
  por campo (`"campo: mensaje"`, ordenada).

### Manejo de errores

- **No encontrado al buscar** (`Mono` vacío): el handler responde 404 `NOT_FOUND`.
- **Cuerpo inválido**: el handler responde 400 `VALIDATION_ERROR` con la lista de mensajes.
- **Manejador global** `ErrorHandler`, registrado con `onError` en `RouterRest`, para las excepciones:

| Excepción                          | Respuesta                                         |
|------------------------------------|---------------------------------------------------|
| `ServerWebInputException` (cuerpo ausente o mal formado, id inválido) | 400 `VALIDATION_ERROR` |
| `NotFoundException` (al actualizar o borrar, ver ADR 0012)            | 404 `NOT_FOUND`        |
| `DuplicateException` (código duplicado, ver ADR 0012)                 | 409 `CONFLICT`         |
| Cualquier otra                                                       | 500 `INTERNAL_ERROR`, y se loguea como `ERROR` una sola vez (ver ADR 0009) |

- En los errores del dominio, `data` es el mensaje de la excepción.

### Tests

- Con `WebTestClient` enlazado directo al `RouterRest` y el caso de uso simulado con Mockito,
  sin levantar el contexto de Spring.

## Consecuencias

- Todos los clientes reciben siempre la misma estructura de respuesta, también en los errores.
- Agregar una clase del dominio implica un paquete nuevo con su handler y DTOs, y sus rutas en `RouterRest`.
- `RouterRest` es una clase `@Configuration`, pero los tests la ejecutan, así que no se excluye de la cobertura.
