# 0005. Configuración

- Estado: Aceptada
- Fecha: 2026-12-06

## Contexto

`catalog` necesita configuración (nombre de la aplicación, conexión a base de datos) y hay que decidir
dónde vive, en qué formato y cómo se manejan los secretos.

## Decisión

- Solo el módulo ejecutable `applications/app-service` tiene configuración:
  `src/main/resources/application.yaml`.
- Los módulos librería (dominio, adaptadores) **nunca** incluyen `application.yaml`.
- Formato **YAML**, con un **único archivo base**. El único perfil es `local`,
  para correr la aplicación en la máquina propia (ADR 0019).
- Los secretos y los valores que dependen del entorno se leen de **variables de entorno** mediante
  placeholders `${VARIABLE}`; nunca se escriben en el archivo.
- Las variables de una base de datos se definen **por partes** y con un **prefijo por base de datos**,
  porque el sistema tendrá varias bases de datos. Para la base de `catalog`:

| Variable              | Uso        |
|-----------------------|------------|
| `CATALOG_DB_HOST`     | Host       |
| `CATALOG_DB_PORT`     | Puerto     |
| `CATALOG_DB_NAME`     | Base       |
| `CATALOG_DB_USERNAME` | Usuario    |
| `CATALOG_DB_PASSWORD` | Contraseña |

- Con esas partes se arman las URLs que se necesiten (R2DBC para la aplicación, JDBC para Flyway).

## Consecuencias

- Toda la configuración de la aplicación está en un solo lugar.
- La aplicación no arranca si faltan las variables de entorno de la base de datos.
- Los tests de los módulos librería no leen `application.yaml`; obtienen su conexión de otra forma (ver ADR 0006).
- Cuando haga falta distinguir otros entornos habrá que decidir si se agregan más perfiles.
