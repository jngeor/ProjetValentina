# 0020. Marca (Brand)

- Estado: Aceptada
- Fecha: 2026-12-24

## Contexto

Dos productos pueden parecer iguales, por ejemplo dos "Arroz extra 5 kg". Lo que los distingue es la marca
(Costeño o Paisana). `catalog` es el servicio de datos maestros del ERP (ADR 0002 de la raíz), así que la marca
es una entidad propia asociada a `Product`.

El ticket PV-11 se hace en dos fases:

1. **Marca sola:** el CRUD completo de `Brand`, sin tocar `Product`. Se valida antes de seguir.
2. **Marca en el producto:** la relación con `Product` y las reglas que dependen de ella.

## Decisión

### Record

```java
public record Brand(UUID id, String name, Instant createdAt, Instant updatedAt)
```

- Paquete: `pe.valentina.catalog.domain.model.brand`.
- `id` es un **UUID v4**, que genera el adaptador.
- **Sin validaciones** en el record, igual que las demás entidades (ADR 0004).
- `createdAt` y `updatedAt` los asigna el caso de uso con el reloj del servidor (ADR 0018).

### Campos

| Campo  | Tipo Java | Columna (`brand`)     | Obligatorio | Largo máx. | Único                                                      |
|--------|-----------|-----------------------|-------------|------------|------------------------------------------------------------|
| `id`   | `UUID`    | `id UUID PRIMARY KEY` | Sí          | —          | Sí (llave primaria)                                        |
| `name` | `String`  | `name VARCHAR(100)`   | Sí          | 100        | Sí, entre las marcas activas, sin distinguir mayúsculas    |

- Solo `name`. No hay código ni descripción.
- La tabla tiene además la columna `active` del borrado lógico (ADR 0006) y las de auditoría (ADR 0018). Se
  crea en `V5__create_brand.sql`.
- La unicidad se aplica con el índice único parcial `brand_name_active_uk ON brand (lower(name)) WHERE active`.
  Si se repite el nombre, el adaptador traduce el error a `DuplicateBrandNameException` (409).
- La comparación ignora mayúsculas (`COSTEÑO` repite a `Costeño`), pero **no** tildes ni ñ: `Costeno` y `Costeño`
  son marcas distintas. Ignorar tildes (extensión `unaccent`) también uniría nombres que sí son distintos, como
  `Peña` y `Pena`.
- La API valida los mismos límites en `BrandRequest` (ADR 0011).

### Gateway

`pe.valentina.catalog.domain.model.brand.gateways.BrandRepository`:

| Operación                                | Retorno       | Notas                                       |
|------------------------------------------|---------------|---------------------------------------------|
| `create(String name, Instant createdAt)` | `Mono<Brand>` | La implementación genera el UUID v4.        |
| `findById(UUID id)`                      | `Mono<Brand>` | `Mono` vacío si no existe o está borrada.   |
| `findAll()`                              | `Flux<Brand>` | Solo las activas.                           |
| `update(Brand brand)`                    | `Mono<Brand>` | Conserva el `createdAt` guardado.           |
| `delete(UUID id, Instant deletedAt)`     | `Mono<Void>`  | Borrado lógico.                             |

- `update` y `delete` terminan con `BrandNotFoundException` (404) si la marca no existe o ya está borrada.
- `create` y `update` terminan con `DuplicateBrandNameException` (409) si el nombre ya lo tiene otra marca activa.

### API

| Método   | Ruta                   | Respuesta                               |
|----------|------------------------|-----------------------------------------|
| `POST`   | `/api/v1/brands`       | `201` con la marca creada               |
| `GET`    | `/api/v1/brands`       | `200` con las marcas activas            |
| `GET`    | `/api/v1/brands/{id}`  | `200`, o `404` si no existe             |
| `PUT`    | `/api/v1/brands/{id}`  | `200` con la marca actualizada          |
| `DELETE` | `/api/v1/brands/{id}`  | `200` sin `data`                        |

No hay búsqueda por nombre.

### Fase 2: marca en el producto

#### Reglas

1. `name` del producto se guarda **sin la marca**. La API devuelve además `displayName`: el nombre seguido de
   un espacio y el nombre de la marca (`Arroz extra 5 kg Costeño`). Sin marca, `displayName` es igual a `name`.
2. La marca es **opcional** en `Product` (servicios, productos a granel). Los productos existentes quedan sin
   marca.
3. Dos productos activos no pueden tener el mismo nombre y la misma marca, sin distinguir mayúsculas
   (`DuplicateProductNameException`, 409). Dos productos sin marca tampoco pueden repetir nombre.
4. La marca de un producto **se puede cambiar**. Se revisa cuando existan los movimientos.
5. Si se envía `brandId`, la marca debe existir: el caso de uso lo valida antes de escribir
   (`BrandNotFoundException`, 404), y la llave foránea queda como respaldo.
6. `PUT /api/v1/products/{id}` reemplaza el producto completo: si no se envía `brandId`, el producto queda sin
   marca.
7. `GET /api/v1/brands/{id}/products` lista los productos activos de la marca (404 si la marca no existe).
8. No se puede borrar una marca con productos activos: `BrandUseCase.delete` termina con
   `BrandHasActiveProductsException` (409).

#### Modelo y persistencia

- `Product` agrega `UUID brandId` y `String brandName` después de `baseUnitOfMeasureId`. `brandName` es solo de
  lectura: el adaptador lo llena al leer y lo ignora al escribir.
- `V6__add_brand_to_product.sql` agrega `brand_id` (nullable, llave foránea `product_brand_id_fk`) y el índice
  único parcial `product_name_brand_active_uk ON product (lower(name), brand_id) NULLS NOT DISTINCT WHERE active`.
  Si ya hay productos activos con el nombre repetido, la migración falla: hay que corregirlos antes.
- Las lecturas usan una sola consulta `product LEFT JOIN brand` que devuelve `ProductRow` (las columnas de
  `product` más `brand_name`). Las escrituras siguen usando `ProductEntity`; después de insertar o actualizar, el
  adaptador vuelve a leer el producto para devolverlo con el nombre de la marca. Si una marca se renombra, el
  `displayName` de sus productos cambia solo.
- El adaptador traduce `product_brand_id_fk` a `BrandNotFoundException` y `product_name_brand_active_uk` a
  `DuplicateProductNameException`; cualquier otra violación de unicidad sigue siendo el SKU.
- `displayName` se arma en el handler (`ProductHandler`), porque el módulo `domain/model` no tiene tests.

### Fuera de este ticket

- **Marcas y proveedores.** Una marca se compra a varios proveedores y un proveedor distribuye varias marcas, así
  que será una relación muchos a muchos en una tabla aparte. Se diseña en el ticket de proveedores.

## Consecuencias

- El contrato de `Product` cambia: la petición acepta `brandId` y la respuesta trae `brandId` y `displayName`.
  Quien hoy actualiza productos sin enviar `brandId` les quita la marca.
- Un producto sin marca ya no puede repetir el nombre de otro producto sin marca.
- `ProductUseCase` recibe también el gateway de marcas, y `BrandUseCase` el de productos.
- `RouterRest.routerFunction` recibe un handler más, así que los tests de las demás rutas pasan un mock de
  `BrandHandler`.
