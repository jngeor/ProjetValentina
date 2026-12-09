# 0015. Avisos 401 de repositorios Maven

- Estado: Aceptada
- Fecha: 2026-12-09

## Contexto

Al compilar `r2dbc-postgresql` Maven mostraba avisos como:

```
[WARNING] Could not transfer metadata /.meta/prefixes.txt from/to flyway-community-db-support (https://maven.pkg.github.com/flyway/flyway-community-db-support): HTTP Status: 401
[WARNING] Could not transfer metadata /.meta/prefixes.txt from/to spring-libs-milestone (https://repo.spring.io/libs-milestone): HTTP Status: 401
[WARNING] Could not transfer metadata /.meta/prefixes.txt from/to MavenFeed (https://red-gate.pkgs.visualstudio.com/MavenFeed/_packaging/MavenFeed/maven/v1/): HTTP Status: 401
```

- No vienen de la configuración del proyecto: los poms de `catalog` no declaran repositorios y no hay
  `settings.xml` propio.
- Los declaran poms de terceros, por ejemplo `flyway-parent` (Flyway llega con Spring Boot). Algunos de
  esos repositorios son privados o requieren autenticación.
- Maven 3.10 intenta leer en cada repositorio un índice (`.meta/prefixes.txt`) para filtrar desde dónde
  descarga cada artefacto; esos repositorios responden 401.
- Las dependencias se descargan igual de Maven Central: el aviso es solo ruido.

## Decisión

- Archivo `inventory/catalog/.mvn/maven.config` con:

```
-Daether.remoteRepositoryFilter.prefixes.resolvePrefixFiles=false
```

- Maven deja de buscar los índices `prefixes.txt` en los repositorios remotos.

## Consecuencias

- El build sale sin esos avisos, en local y en CI (`build.yml` ejecuta `./mvnw` desde `inventory/catalog`).
- Se pierde el filtro por prefijos: Maven puede consultar repositorios que no tienen un artefacto antes
  de encontrarlo. No afecta el resultado del build.
- La opción aplica a cualquier `./mvnw` o `mvn` ejecutado desde `inventory/catalog`.
