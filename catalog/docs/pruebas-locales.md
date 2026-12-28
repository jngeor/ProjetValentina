# Pruebas locales de catalog

Guía para probar la API en una máquina propia: PostgreSQL instalado, la aplicación corriendo desde el IDE y las
llamadas desde Bruno o Postman.

## 1. Requisitos

- JDK 21.
- PostgreSQL 18.
- Un IDE con soporte para Maven y Lombok (por ejemplo, IntelliJ IDEA).
- Bruno o Postman.

## 2. Base de datos

Conectarse a PostgreSQL como administrador (usuario `postgres`, con pgAdmin o `psql`) y ejecutar, una sentencia
a la vez:

```sql
CREATE USER catalog WITH PASSWORD 'catalog';
CREATE DATABASE catalog OWNER catalog;
```

Las tablas no se crean a mano: Flyway las crea cuando arranca la aplicación.

## 3. Configuración

En `applications/app-service/src/main/resources/`, copiar `application-local.yaml.example` como
`application-local.yaml` y poner los datos del PostgreSQL propio:

```yaml
CATALOG_DB_HOST: localhost
CATALOG_DB_PORT: 5432
CATALOG_DB_NAME: catalog
CATALOG_DB_USERNAME: catalog
CATALOG_DB_PASSWORD: "catalog"
```

`application-local.yaml` está ignorado por git: no se sube al repositorio.

## 4. Correr la aplicación desde el IDE

1. Abrir `catalog/pom.xml` como proyecto y esperar a que se descarguen las dependencias.
2. Verificar que el proyecto use el JDK 21.
3. En la configuración de ejecución de `AppServiceApplication` (módulo `app-service`), agregar la variable de
   entorno `SPRING_PROFILES_ACTIVE=local`. En IntelliJ: *Run > Edit Configurations > Environment variables*;
   si el campo no aparece, se activa en *Modify options > Environment variables*. No va en *VM options* ni en
   *Program arguments*.
4. Ejecutar `AppServiceApplication` con esa configuración. El log debe decir
   `The following 1 profile is active: "local"`.

Para comprobar que arrancó, `http://localhost:8080/actuator/health` debe responder `"status":"UP"`.

| Si falla con                                        | Revisar                                                          |
|-----------------------------------------------------|------------------------------------------------------------------|
| `No active profile set`                             | Que `SPRING_PROFILES_ACTIVE=local` esté en la configuración que se ejecuta |
| `Could not resolve placeholder 'CATALOG_DB_...'`    | Que el perfil `local` esté activo y exista `application-local.yaml` |
| `password authentication failed`                    | Usuario y contraseña en `application-local.yaml`                 |
| `Connection refused`                                | Que PostgreSQL esté corriendo, y el host y el puerto             |
| `Port 8080 was already in use`                      | Cerrar el programa que ocupa el puerto 8080                      |

## 5. Probar con Bruno

1. *Open Collection* y elegir la carpeta `catalog/bruno/`.
2. Elegir el entorno **local**.
3. Correr la colección completa con el runner, o las carpetas en orden: `Unidades de medida`, `Categorias`,
   `Marcas`, `Productos`, `Sucursales`, `Almacenes` y `Borrados`. Los ids se guardan solos para los requests siguientes.

Cada request comprueba el `status` y el `type` de la respuesta. La colección se puede correr varias veces.

## 6. Probar con Postman

Los casos de la sección 7 se importan uno por uno: *Import* y pegar el curl. También funcionan en una terminal
bash (en Windows, Git Bash).

En Git Bash de Windows, los textos con ñ o tildes (por ejemplo, `Costeño` en los casos de marcas) no se envían
bien desde la línea de comandos: la API responde `400` con `Failed to read HTTP message`. No es un error de la
API. En esos casos, usar Postman o Bruno, o guardar el cuerpo en un archivo UTF-8 y enviarlo con
`--data-binary @archivo.json`.

Los valores `{{unitOfMeasureId}}`, `{{rootCategoryId}}`, `{{childCategoryId}}`, `{{productId}}`,
`{{brandId}}`, `{{branchId}}` y `{{warehouseId}}` son ids que devuelven los casos de creación. En Postman se crean como variables de un entorno con
esos mismos nombres; en la terminal se reemplazan a mano.

## 7. Casos de prueba

Se ejecutan en orden, porque unos dependen de los datos de otros. Al terminar los borrados se pueden volver a
ejecutar desde el principio.

Todas las respuestas tienen el mismo formato. En un error, `data` trae la explicación:

```json
{ "code": 201, "type": "SUCCESS", "data": { } }
```

En cada caso, *Esperado* indica el status HTTP (igual a `code`) y el `type`. Al reportar una observación, incluir
el código del caso (por ejemplo, `PR-06`), el request enviado y la respuesta recibida.

### Unidades de medida

#### UM-01. Crear unidad

Esperado: `201` `SUCCESS`. Guardar `data.id` como `unitOfMeasureId`.

```bash
curl -X POST 'http://localhost:8080/api/v1/units-of-measure' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "CAJA",
  "name": "Caja"
}'
```

#### UM-02. Listar unidades

Esperado: `200` `SUCCESS`. `data` es una lista que incluye la unidad creada.

```bash
curl -X GET 'http://localhost:8080/api/v1/units-of-measure'
```

#### UM-03. Buscar unidad por id

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/units-of-measure/{{unitOfMeasureId}}'
```

#### UM-04. Buscar unidad por código

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/units-of-measure/code/CAJA'
```

#### UM-05. Actualizar unidad

Esperado: `200` `SUCCESS`. `data.name` es `Caja grande`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/units-of-measure/{{unitOfMeasureId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "CAJA",
  "name": "Caja grande"
}'
```

#### UM-06. Error: código duplicado

Esperado: `409` `CONFLICT`.

```bash
curl -X POST 'http://localhost:8080/api/v1/units-of-measure' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "CAJA",
  "name": "Otra"
}'
```

#### UM-07. Error: cuerpo inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X POST 'http://localhost:8080/api/v1/units-of-measure' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "",
  "name": ""
}'
```

#### UM-08. Error: unidad inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/units-of-measure/00000000-0000-4000-8000-000000000000'
```

#### UM-09. Error: id inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X GET 'http://localhost:8080/api/v1/units-of-measure/no-es-uuid'
```

### Categorías

#### CA-01. Crear categoría raíz

Esperado: `201` `SUCCESS`. Guardar `data.id` como `rootCategoryId`.

```bash
curl -X POST 'http://localhost:8080/api/v1/categories' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Ropa",
  "description": "Prendas de vestir"
}'
```

#### CA-02. Crear categoría hija

Esperado: `201` `SUCCESS`. Guardar `data.id` como `childCategoryId`.

```bash
curl -X POST 'http://localhost:8080/api/v1/categories' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Camisas",
  "parentCategoryId": "{{rootCategoryId}}"
}'
```

#### CA-03. Listar categorías

Esperado: `200` `SUCCESS`. `data` es una lista que incluye las dos categorías.

```bash
curl -X GET 'http://localhost:8080/api/v1/categories'
```

#### CA-04. Buscar categoría por id

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/categories/{{childCategoryId}}'
```

#### CA-05. Hijos de la raíz

Esperado: `200` `SUCCESS`. `data` contiene la categoría `Camisas`.

```bash
curl -X GET 'http://localhost:8080/api/v1/categories/{{rootCategoryId}}/children'
```

#### CA-06. Actualizar categoría

Esperado: `200` `SUCCESS`. `data.description` es `Todas las camisas`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/categories/{{childCategoryId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Camisas",
  "description": "Todas las camisas",
  "parentCategoryId": "{{rootCategoryId}}"
}'
```

#### CA-07. Error: nombre duplicado en el mismo padre

Esperado: `409` `CONFLICT`. No distingue mayúsculas de minúsculas.

```bash
curl -X POST 'http://localhost:8080/api/v1/categories' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "camisas",
  "parentCategoryId": "{{rootCategoryId}}"
}'
```

#### CA-08. Error: padre inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X POST 'http://localhost:8080/api/v1/categories' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Huerfana",
  "parentCategoryId": "00000000-0000-4000-8000-000000000000"
}'
```

#### CA-09. Error: ciclo (la raíz bajo su hija)

Esperado: `409` `CONFLICT`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/categories/{{rootCategoryId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Ropa",
  "parentCategoryId": "{{childCategoryId}}"
}'
```

#### CA-10. Error: hijos de categoría inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/categories/00000000-0000-4000-8000-000000000000/children'
```

#### CA-11. Error: cuerpo inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X POST 'http://localhost:8080/api/v1/categories' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": ""
}'
```

### Marcas

#### MA-01. Crear marca

Esperado: `201` `SUCCESS`. Guardar `data.id` como `brandId`.

```bash
curl -X POST 'http://localhost:8080/api/v1/brands' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Costeño"
}'
```

#### MA-02. Listar marcas

Esperado: `200` `SUCCESS`. `data` es una lista que incluye la marca creada.

```bash
curl -X GET 'http://localhost:8080/api/v1/brands'
```

#### MA-03. Buscar marca por id

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/brands/{{brandId}}'
```

#### MA-04. Actualizar marca

Esperado: `200` `SUCCESS`. `data.name` es `Costeño Premium`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/brands/{{brandId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "Costeño Premium"
}'
```

#### MA-05. Error: nombre duplicado (sin importar mayúsculas)

Esperado: `409` `CONFLICT`.

```bash
curl -X POST 'http://localhost:8080/api/v1/brands' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": "COSTEÑO PREMIUM"
}'
```

#### MA-06. Error: cuerpo inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X POST 'http://localhost:8080/api/v1/brands' \
  -H 'Content-Type: application/json' \
  -d '{
  "name": ""
}'
```

#### MA-07. Error: marca inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/brands/00000000-0000-4000-8000-000000000000'
```

#### MA-08. Error: id inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X GET 'http://localhost:8080/api/v1/brands/no-es-uuid'
```

### Productos

#### PR-01. Crear producto

Esperado: `201` `SUCCESS`. Guardar `data.id` como `productId`. `data.displayName` es `Camisa blanca` seguido del
nombre de la marca (`Camisa blanca Costeño Premium`).

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-001",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "{{childCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "brandId": "{{brandId}}",
  "type": "GOOD"
}'
```

#### PR-02. Listar productos

Esperado: `200` `SUCCESS`. `data` es una lista que incluye el producto creado.

```bash
curl -X GET 'http://localhost:8080/api/v1/products'
```

#### PR-03. Buscar producto por id

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/products/{{productId}}'
```

#### PR-04. Buscar producto por SKU

Esperado: `200` `SUCCESS`. No distingue mayúsculas de minúsculas.

```bash
curl -X GET 'http://localhost:8080/api/v1/products/sku/prd-001'
```

#### PR-05. Productos de la categoría

Esperado: `200` `SUCCESS`. `data` contiene el producto creado.

```bash
curl -X GET 'http://localhost:8080/api/v1/categories/{{childCategoryId}}/products'
```

#### PR-06. Actualizar producto (cambia de categoría)

Esperado: `200` `SUCCESS`. `data.categoryId` es la categoría raíz. Si se omite `brandId`, el producto queda sin
marca.

```bash
curl -X PUT 'http://localhost:8080/api/v1/products/{{productId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-001",
  "name": "Camisa celeste",
  "description": "Camisa manga larga",
  "categoryId": "{{rootCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "brandId": "{{brandId}}",
  "type": "GOOD"
}'
```

#### PR-07. Error: SKU duplicado

Esperado: `409` `CONFLICT`.

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "prd-001",
  "name": "Otra camisa",
  "description": "Camisa manga larga",
  "categoryId": "{{childCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "type": "GOOD"
}'
```

#### PR-08. Error: cambiar el SKU

Esperado: `409` `CONFLICT`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/products/{{productId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "OTRO-001",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "{{rootCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "type": "GOOD"
}'
```

#### PR-09. Error: cambiar la unidad base

Esperado: `409` `CONFLICT`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/products/{{productId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-001",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "{{rootCategoryId}}",
  "baseUnitOfMeasureId": "00000000-0000-4000-8000-000000000000",
  "type": "GOOD"
}'
```

#### PR-10. Error: cambiar el tipo

Esperado: `409` `CONFLICT`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/products/{{productId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-001",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "{{rootCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "type": "SERVICE"
}'
```

#### PR-11. Error: categoría inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-002",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "00000000-0000-4000-8000-000000000000",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "type": "GOOD"
}'
```

#### PR-12. Error: unidad inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-003",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "{{childCategoryId}}",
  "baseUnitOfMeasureId": "00000000-0000-4000-8000-000000000000",
  "type": "GOOD"
}'
```

#### PR-13. Error: tipo inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-004",
  "name": "Camisa blanca",
  "description": "Camisa manga larga",
  "categoryId": "{{childCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "type": "KIT"
}'
```

#### PR-14. Error: productos de categoría inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/categories/00000000-0000-4000-8000-000000000000/products'
```

#### PR-15. Productos de la marca

Esperado: `200` `SUCCESS`. `data` incluye el producto creado.

```bash
curl -X GET 'http://localhost:8080/api/v1/brands/{{brandId}}/products'
```

#### PR-16. Error: mismo nombre y misma marca

Esperado: `409` `CONFLICT`. Sin distinguir mayúsculas; el mismo nombre con otra marca sí se acepta.

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-002",
  "name": "CAMISA CELESTE",
  "categoryId": "{{childCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "brandId": "{{brandId}}",
  "type": "GOOD"
}'
```

#### PR-17. Error: marca inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X POST 'http://localhost:8080/api/v1/products' \
  -H 'Content-Type: application/json' \
  -d '{
  "sku": "PRD-003",
  "name": "Pantalón",
  "categoryId": "{{childCategoryId}}",
  "baseUnitOfMeasureId": "{{unitOfMeasureId}}",
  "brandId": "00000000-0000-4000-8000-000000000000",
  "type": "GOOD"
}'
```

#### PR-18. Error: productos de marca inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/brands/00000000-0000-4000-8000-000000000000/products'
```

### Sucursales

#### SU-01. Crear sucursal

Esperado: `201` `SUCCESS`. Guardar `data.id` como `branchId`.

```bash
curl -X POST 'http://localhost:8080/api/v1/branches' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "SUC-001",
  "name": "Lima Centro",
  "address": "Jr. Cusco 100, Lima"
}'
```

#### SU-02. Listar sucursales

Esperado: `200` `SUCCESS`. `data` es una lista que incluye la sucursal creada.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches'
```

#### SU-03. Buscar sucursal por id

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches/{{branchId}}'
```

#### SU-04. Buscar sucursal por código

Esperado: `200` `SUCCESS`. Encuentra `SUC-001` sin distinguir mayúsculas.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches/code/suc-001'
```

#### SU-05. Actualizar sucursal

Esperado: `200` `SUCCESS`. `data.name` es `Lima Norte`. Si se omite `address`, la sucursal queda sin
dirección.

```bash
curl -X PUT 'http://localhost:8080/api/v1/branches/{{branchId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "SUC-001",
  "name": "Lima Norte",
  "address": "Av. Arequipa 200, Lima"
}'
```

#### SU-06. Error: código duplicado (sin importar mayúsculas)

Esperado: `409` `CONFLICT`.

```bash
curl -X POST 'http://localhost:8080/api/v1/branches' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "suc-001",
  "name": "Otra sucursal"
}'
```

#### SU-07. Error: nombre duplicado (sin importar mayúsculas)

Esperado: `409` `CONFLICT`.

```bash
curl -X POST 'http://localhost:8080/api/v1/branches' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "SUC-002",
  "name": "LIMA NORTE"
}'
```

#### SU-08. Error: cambiar el código

Esperado: `409` `CONFLICT`. El código no se puede cambiar.

```bash
curl -X PUT 'http://localhost:8080/api/v1/branches/{{branchId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "SUC-002",
  "name": "Lima Norte"
}'
```

#### SU-09. Error: cuerpo inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X POST 'http://localhost:8080/api/v1/branches' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "",
  "name": ""
}'
```

#### SU-10. Error: sucursal inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches/00000000-0000-4000-8000-000000000000'
```

#### SU-11. Error: id inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches/no-es-uuid'
```

### Almacenes

#### AL-01. Crear almacén

Esperado: `201` `SUCCESS`. Guardar `data.id` como `warehouseId`.

```bash
curl -X POST 'http://localhost:8080/api/v1/warehouses' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "{{branchId}}",
  "code": "ALM-001",
  "name": "Principal",
  "address": "Av. Argentina 300, Lima"
}'
```

#### AL-02. Listar almacenes

Esperado: `200` `SUCCESS`. `data` es una lista que incluye el almacén creado.

```bash
curl -X GET 'http://localhost:8080/api/v1/warehouses'
```

#### AL-03. Buscar almacén por id

Esperado: `200` `SUCCESS`.

```bash
curl -X GET 'http://localhost:8080/api/v1/warehouses/{{warehouseId}}'
```

#### AL-04. Buscar almacén por código

Esperado: `200` `SUCCESS`. Encuentra `ALM-001` sin distinguir mayúsculas.

```bash
curl -X GET 'http://localhost:8080/api/v1/warehouses/code/alm-001'
```

#### AL-05. Almacenes de la sucursal

Esperado: `200` `SUCCESS`. `data` es una lista que incluye el almacén creado.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches/{{branchId}}/warehouses'
```

#### AL-06. Actualizar almacén

Esperado: `200` `SUCCESS`. `data.name` es `Central`. Si se omite `address`, el almacén queda sin dirección.

```bash
curl -X PUT 'http://localhost:8080/api/v1/warehouses/{{warehouseId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "{{branchId}}",
  "code": "ALM-001",
  "name": "Central",
  "address": "Av. Colonial 500, Lima"
}'
```

#### AL-07. Error: código duplicado (sin importar mayúsculas)

Esperado: `409` `CONFLICT`. El código no se repite en toda la empresa, aunque sea otra sucursal.

```bash
curl -X POST 'http://localhost:8080/api/v1/warehouses' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "{{branchId}}",
  "code": "alm-001",
  "name": "Otro"
}'
```

#### AL-08. Error: nombre duplicado en la sucursal (sin importar mayúsculas)

Esperado: `409` `CONFLICT`. El mismo nombre en otra sucursal sí se acepta.

```bash
curl -X POST 'http://localhost:8080/api/v1/warehouses' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "{{branchId}}",
  "code": "ALM-002",
  "name": "CENTRAL"
}'
```

#### AL-09. Error: cambiar el código

Esperado: `409` `CONFLICT`.

```bash
curl -X PUT 'http://localhost:8080/api/v1/warehouses/{{warehouseId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "{{branchId}}",
  "code": "ALM-002",
  "name": "Central"
}'
```

#### AL-10. Error: cambiar la sucursal

Esperado: `409` `CONFLICT`. Un almacén no se puede pasar a otra sucursal.

```bash
curl -X PUT 'http://localhost:8080/api/v1/warehouses/{{warehouseId}}' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "00000000-0000-4000-8000-000000000000",
  "code": "ALM-001",
  "name": "Central"
}'
```

#### AL-11. Error: sucursal inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X POST 'http://localhost:8080/api/v1/warehouses' \
  -H 'Content-Type: application/json' \
  -d '{
  "branchId": "00000000-0000-4000-8000-000000000000",
  "code": "ALM-002",
  "name": "Otro"
}'
```

#### AL-12. Error: almacenes de sucursal inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/branches/00000000-0000-4000-8000-000000000000/warehouses'
```

#### AL-13. Error: cuerpo inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X POST 'http://localhost:8080/api/v1/warehouses' \
  -H 'Content-Type: application/json' \
  -d '{
  "code": "",
  "name": ""
}'
```

#### AL-14. Error: almacén inexistente

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/warehouses/00000000-0000-4000-8000-000000000000'
```

#### AL-15. Error: id inválido

Esperado: `400` `VALIDATION_ERROR`.

```bash
curl -X GET 'http://localhost:8080/api/v1/warehouses/no-es-uuid'
```

### Borrados

#### BO-01. Error: borrar unidad con productos

Esperado: `409` `CONFLICT`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/units-of-measure/{{unitOfMeasureId}}'
```

#### BO-02. Error: borrar categoría con hijos

Esperado: `409` `CONFLICT`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/categories/{{rootCategoryId}}'
```

#### BO-03. Borrar categoría hija

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/categories/{{childCategoryId}}'
```

#### BO-04. Error: borrar categoría con productos

Esperado: `409` `CONFLICT`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/categories/{{rootCategoryId}}'
```

#### BO-05. Error: borrar marca con productos

Esperado: `409` `CONFLICT`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/brands/{{brandId}}'
```

#### BO-06. Borrar producto

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/products/{{productId}}'
```

#### BO-07. Error: buscar producto borrado

Esperado: `404` `NOT_FOUND`.

```bash
curl -X GET 'http://localhost:8080/api/v1/products/{{productId}}'
```

#### BO-08. Borrar categoría raíz

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/categories/{{rootCategoryId}}'
```

#### BO-09. Borrar unidad

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/units-of-measure/{{unitOfMeasureId}}'
```

#### BO-10. Error: borrar unidad ya borrada

Esperado: `404` `NOT_FOUND`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/units-of-measure/{{unitOfMeasureId}}'
```

#### BO-11. Borrar marca

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/brands/{{brandId}}'
```

#### BO-12. Error: borrar marca ya borrada

Esperado: `404` `NOT_FOUND`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/brands/{{brandId}}'
```

#### BO-13. Error: borrar sucursal con almacenes

Esperado: `409` `CONFLICT`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/branches/{{branchId}}'
```

#### BO-14. Borrar almacén

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/warehouses/{{warehouseId}}'
```

#### BO-15. Error: borrar almacén ya borrado

Esperado: `404` `NOT_FOUND`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/warehouses/{{warehouseId}}'
```

#### BO-16. Borrar sucursal

Esperado: `200` `SUCCESS`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/branches/{{branchId}}'
```

#### BO-17. Error: borrar sucursal ya borrada

Esperado: `404` `NOT_FOUND`.

```bash
curl -X DELETE 'http://localhost:8080/api/v1/branches/{{branchId}}'
```
