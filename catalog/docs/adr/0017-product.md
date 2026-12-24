# 0017. Producto (Product)

- Estado: Aceptada
- Fecha: 2026-12-12

## Contexto

El objetivo final es un ERP completo y el inventario es el punto de partida. `Product` es el dato maestro del
que dependerán compras, ventas, almacén, contabilidad y facturación. Se relaciona con `Category` (ADR 0016) y
con `UnitOfMeasure` (ADR 0004).

Se separa lo que es del **catálogo** de lo que pertenece a otros módulos aunque hable del producto: stock,
mínimos y máximos (por almacén), precios, costos y proveedores **no** van en `Product`.

## Decisión

### Record

```java
public record Product(UUID id, String sku, String name, String description, UUID categoryId,
                      UUID baseUnitOfMeasureId, ProductType type)
```

- Paquete: `pe.valentina.catalog.domain.model.product`.
- `id` es un **UUID v4**.
- **Sin validaciones** en el record.
- Desde el ADR 0020 el record tiene `UUID brandId` y `String brandName` (marca opcional) después de
  `baseUnitOfMeasureId`, y la respuesta trae `displayName`.
- Desde el ADR 0018 el record termina con `Instant createdAt, Instant updatedAt`, y `create` y `delete` del
  gateway reciben la fecha que asigna el caso de uso.
- `ProductType` es un enum del dominio con `GOOD` (bien) y `SERVICE` (servicio). Agregar un valor (por ejemplo,
  kit) es una migración nueva que amplíe el `CHECK`.
- La categoría y la unidad base se guardan **solo como id**.

### Campos

| Campo                 | Tipo Java     | Columna (`product`)                                                     | Obligatorio | Largo máx. | Único                                 |
|-----------------------|---------------|-------------------------------------------------------------------------|-------------|------------|---------------------------------------|
| `id`                  | `UUID`        | `id UUID PRIMARY KEY`                                                   | Sí          | —          | Sí (llave primaria)                   |
| `sku`                 | `String`      | `sku VARCHAR(30)`                                                       | Sí          | 30         | Sí, entre los productos activos       |
| `name`                | `String`      | `name VARCHAR(200)`                                                     | Sí          | 200        | No                                    |
| `description`         | `String`      | `description VARCHAR(500)`                                              | No          | 500        | No                                    |
| `categoryId`          | `UUID`        | `category_id UUID REFERENCES category (id)`                              | Sí          | —          | No                                    |
| `baseUnitOfMeasureId` | `UUID`        | `base_unit_of_measure_id UUID REFERENCES unit_of_measure (id)`           | Sí          | —          | No                                    |
| `type`                | `ProductType` | `type VARCHAR(20) CHECK (type IN ('GOOD', 'SERVICE'))`                  | Sí          | 20         | No                                    |

- La tabla también tiene la columna `active` del borrado lógico, que no forma parte del record (ver ADR 0006).
- `sku` es el código interno. Su unicidad **no distingue mayúsculas** ("cam-001" choca con "CAM-001") y se aplica
  con el índice único parcial `product_sku_active_uk` sobre `lower(sku) WHERE active`. Se guarda tal como llega.
- `type` se guarda como texto con `CHECK` y no como `ENUM` de PostgreSQL: es más fácil de ampliar y R2DBC lo
  mapea directo al enum de Java.
- Las llaves foráneas tienen nombre propio (`product_category_id_fk`, `product_base_unit_of_measure_id_fk`)
  para que el adaptador las distinga.
- Un producto puede estar en **cualquier nivel** de la jerarquía de categorías, no solo en las hojas.
- La API valida los mismos límites en el DTO de entrada (ver ADR 0011).

### Reglas

Se aplican en los casos de uso (ADR 0010):

| Regla                                                       | Operación                       | Excepción                                      | HTTP |
|-------------------------------------------------------------|---------------------------------|------------------------------------------------|------|
| La categoría debe existir y estar activa                    | `create`, `update`              | `CategoryNotFoundException`                    | 404  |
| La unidad base debe existir y estar activa                  | `create`                        | `UnitOfMeasureNotFoundException`               | 404  |
| El `sku` no se puede cambiar                                | `update`                        | `ProductSkuChangeNotAllowedException`          | 409  |
| La unidad base no se puede cambiar                          | `update`                        | `ProductBaseUnitChangeNotAllowedException`     | 409  |
| El tipo no se puede cambiar                                 | `update`                        | `ProductTypeChangeNotAllowedException`         | 409  |
| No se borra una categoría con productos activos             | `delete` de `Category`          | `CategoryHasActiveProductsException`           | 409  |
| No se borra una unidad de medida con productos activos      | `delete` de `UnitOfMeasure`     | `UnitOfMeasureHasActiveProductsException`      | 409  |

- `sku`, unidad base y tipo son **inmutables desde el inicio**: cuando exista el stock, cambiarlos rompería
  los movimientos ya registrados. El `PUT` usa el mismo DTO que el `POST`; si uno de esos valores es distinto
  del actual, responde 409. La comparación del `sku` es exacta: cambiar solo mayúsculas también es un cambio.
- La categoría **sí** se puede cambiar (reclasificar un producto).
- En `update` no se vuelve a validar la unidad base: es igual a la actual, y una unidad con productos activos
  no se puede borrar.
- `update` de un producto inexistente responde `ProductNotFoundException` (404) antes de revisar las reglas.
- Las dos últimas reglas hacen que `CategoryUseCase` y `UnitOfMeasureUseCase` reciban también el
  `ProductRepository`.
- Las llaves foráneas son un respaldo: si la categoría o la unidad se borran entre la validación y la escritura,
  el adaptador responde las mismas excepciones 404.

### Gateway

`pe.valentina.catalog.domain.model.product.gateways.ProductRepository`:

| Operación                                                                                         | Retorno           | Notas                                         |
|---------------------------------------------------------------------------------------------------|-------------------|-----------------------------------------------|
| `create(String sku, String name, String description, UUID categoryId, UUID baseUnitOfMeasureId, ProductType type)` | `Mono<Product>` | La implementación genera el UUID v4. |
| `findById(UUID id)`                                                                               | `Mono<Product>`   |                                               |
| `findBySku(String sku)`                                                                           | `Mono<Product>`   | Sin distinguir mayúsculas.                    |
| `findAll()`                                                                                       | `Flux<Product>`   |                                               |
| `findByCategoryId(UUID categoryId)`                                                               | `Flux<Product>`   | Solo los productos directos de la categoría.  |
| `existsByCategoryId(UUID categoryId)`                                                             | `Mono<Boolean>`   | Hay productos activos en la categoría.        |
| `existsByBaseUnitOfMeasureId(UUID baseUnitOfMeasureId)`                                           | `Mono<Boolean>`   | Hay productos activos con esa unidad base.    |
| `update(Product product)`                                                                         | `Mono<Product>`   |                                               |
| `delete(UUID id)`                                                                                 | `Mono<Void>`      |                                               |

- Cuando el registro no existe, `findById` y `findBySku` devuelven un **`Mono` vacío**, y `update` y `delete`
  terminan con `ProductNotFoundException` (ver ADR 0012).
- Si otro producto activo ya tiene ese `sku`, `create` termina con `DuplicateProductSkuException` (409).

### API

Mismas convenciones que `UnitOfMeasure` (ADR 0011).

| Método | Ruta                                  | Uso                                     | Éxito |
|--------|---------------------------------------|-----------------------------------------|-------|
| POST   | `/api/v1/products`                    | Crear                                   | 201   |
| GET    | `/api/v1/products`                    | Listar                                  | 200   |
| GET    | `/api/v1/products/{id}`               | Buscar por id                           | 200   |
| GET    | `/api/v1/products/sku/{sku}`          | Buscar por SKU (sin distinguir mayúsculas) | 200 |
| GET    | `/api/v1/categories/{id}/products`    | Productos directos de una categoría     | 200; 404 si la categoría no existe |
| PUT    | `/api/v1/products/{id}`               | Actualizar                              | 200   |
| DELETE | `/api/v1/products/{id}`               | Borrar                                  | 200, con `data: null`; 404 si no existe |

- `/categories/{id}/products` lo atiende `ProductHandler`: devuelve productos aunque la ruta cuelgue de categorías.
- La respuesta lleva **solo los ids** de la categoría y de la unidad base, sin sus nombres.
- Un `type` que no sea `GOOD` ni `SERVICE` responde 400.

### Fuera de este ADR (tickets propios)

- **Conversiones y presentaciones** (por ejemplo, 1 caja = 12 unidades), pendientes desde el ADR 0004.
- **Auditoría** (`createdAt`, `updatedAt`, `createdBy`), transversal a todas las entidades. `createdAt` y
  `updatedAt` se resolvieron en el ADR 0018; `createdBy` espera a la autenticación.
- **Segunda etapa del producto**: control por lote o serie, vencimiento, compra/venta, códigos de barras, marca,
  datos físicos y fiscales.

## Consecuencias

- Borrar una categoría o una unidad de medida ahora puede responder 409 si tiene productos activos.
- `UnitOfMeasureUseCase` deja de solo delegar: tiene su primera regla.
- Los casos de uso pueden depender de gateways de otras clases del dominio.
- Para corregir un `sku`, una unidad base o un tipo mal cargados hay que borrar el producto y crear uno nuevo.
