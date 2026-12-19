# 0019. Dockerfile y entorno local de pruebas

- Estado: Aceptada
- Fecha: 2026-12-17

## Contexto

Hasta ahora PostgreSQL solo existía dentro de los tests (Testcontainers, ADR 0014) y no había forma de levantar
`catalog` para probar la API a mano. El destino final es Kubernetes, donde la aplicación y la base de datos se
despliegan por separado.

Además, una persona externa al desarrollo debe poder validar la API: baja el código, instala PostgreSQL, corre la
aplicación desde su IDE y llama a los endpoints desde Bruno o Postman.

## Decisión

### Flujo principal de pruebas

`docs/pruebas-locales.md` tiene todo el recorrido, sin Docker:

- PostgreSQL instalado en la máquina, con una base vacía; Flyway crea las tablas.
- Perfil de Spring **`local`**: `application-local.yaml` (ignorado por git) define las `CATALOG_DB_*` que lee
  `application.yaml`. Se copia de `application-local.yaml.example` (versionado), en la misma carpeta.
- El perfil se activa con la variable de entorno `SPRING_PROFILES_ACTIVE=local` en la configuración de ejecución,
  que funciona en cualquier IDE.
- Un curl por caso con su resultado esperado, para importarlos en Postman. Cubren lo mismo que la colección de
  Bruno. No se mantiene una colección de Postman aparte.
- El Maven Wrapper usa **Maven 3.9.16**: el importador de IntelliJ IDEA 2025.2.4 falla con Maven 3.10.2
  (`No implementation for ArtifactHandlerManager was bound`).

Docker queda como alternativa opcional.

### Dockerfile

`deployment/Dockerfile`, siguiendo el estándar de los otros proyectos, adaptado a Maven:

- **Multi-stage**: la etapa `build` (`eclipse-temurin:21-jdk-alpine`) compila con `mvnw` solo `app-service` y sus
  módulos (`-pl applications/app-service -am`), sin tests. La imagen se construye en cualquier máquina con
  Docker, sin compilar antes. Los tests y la cobertura siguen en `./mvnw verify` y en CI.
- **Runtime** `eclipse-temurin:21-jre-alpine`.
- **Capas de Spring Boot**: el jar se extrae con `-Djarmode=tools extract --layers` y se copia en el orden
  `dependencies`, `spring-boot-loader`, `snapshot-dependencies` y `application`. Un cambio de código solo
  reconstruye la última capa.
- **Usuario no root** `valentina`.
- `JAVA_OPTS` con `-XX:MaxRAMPercentage=70`, para que la JVM respete el límite de memoria del contenedor.
- `HEALTHCHECK` contra `/actuator/health`.
- El contexto de build es `inventory/catalog`. `Dockerfile.dockerignore` deja fuera `target/`, `docs/`,
  `bruno/`, `deployment/`, los `.env` y `application-local.*`, para que las credenciales locales no queden en la
  imagen.
- Antes de compilar se quitan los CR de `mvnw` y de `.mvn/`: un checkout de Windows con `core.autocrlf=true` los
  trae con CRLF, y el shell de Linux no los puede ejecutar.

```bash
# desde inventory/catalog
docker build -f deployment/Dockerfile -t valentina/catalog:local .
```

### Actuator

`app-service` agrega `spring-boot-starter-actuator` y expone **solo** el endpoint `health`
(`management.endpoints.web.exposure.include: health`). El estado incluye la conexión a la base de datos, y
servirá para las probes de Kubernetes (`liveness`, `readiness`).

### Base de datos con Docker (opcional)

`deployment/local/compose.yaml` levanta **solo** PostgreSQL 18 (`postgres:18-alpine`, la misma versión de los
tests), separado de la aplicación:

- Contenedor `catalog-postgres`, publicado en el puerto **5433** para no chocar con otros PostgreSQL de la máquina.
- Volumen `catalog-postgres-data` montado en `/var/lib/postgresql` (la ruta que esperan las imágenes de la
  versión 18): los datos se conservan entre reinicios.
- `healthcheck` con `pg_isready`.

### Variables para Docker

`deployment/local/.env.example` (versionado) se copia a `deployment/local/.env` (ignorado por git). Tiene las
variables `CATALOG_DB_*` que lee `application.yaml` (ADR 0005), y el compose las usa para crear la base, el
usuario y la contraseña. Para correr la aplicación en un contenedor se sobreescribe
`CATALOG_DB_HOST=host.docker.internal`.

### Colección de Bruno

`inventory/catalog/bruno/` en formato `.bru`, solo para `catalog`:

- Entorno `local` con `baseUrl = http://localhost:8080`.
- Carpetas en orden: `Unidades de medida`, `Categorias`, `Productos` y `Borrados`. Cubren el CRUD, las rutas
  propias y los errores principales (400, 404, 409 de duplicado y de reglas de negocio).
- Scripts post-respuesta que guardan los ids creados (`unitOfMeasureId`, `rootCategoryId`, `childCategoryId`,
  `productId`) para los requests siguientes.
- El primer request genera un sufijo con la hora (`suffix`) que se usa en códigos, nombres y SKUs: la colección
  se puede correr varias veces sobre la misma base sin chocar con los datos anteriores.
- Assertions básicas en cada request: `res.status` y `res.body.type`. Así la colección completa se puede correr
  con el runner de Bruno.

## Consecuencias

- Se puede probar la misma imagen que irá a Kubernetes, o correr la aplicación desde el IDE contra la misma base.
- La colección y los casos de `pruebas-locales.md` son la prueba de usuario de la API y se mantienen junto con el
  código: un endpoint o regla nueva debe agregar sus requests y sus casos en los dos lugares.
- `app-service` tiene una dependencia más (Actuator), sin código propio.
- Los manifiestos de Kubernetes y la construcción de la imagen en CI quedan para cuando se decidan.
