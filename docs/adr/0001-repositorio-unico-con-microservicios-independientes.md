# 0001. Repositorio único con microservicios independientes

- Estado: Aceptada
- Fecha: 2026-12-06
- Actualizada por: ADR 0002 (`catalog` pasa a la raíz del repositorio)

## Contexto

El dominio de inventario va a estar formado por varios microservicios. El primero es `catalog`.
Hay que decidir cómo se organizan en el repositorio.

## Decisión

- Por ahora se usa **un solo repositorio**.
- `inventory/` es solo una **carpeta que agrupa microservicios independientes**; no es un proyecto Maven.
- Cada microservicio es un **proyecto Maven completo** dentro de `inventory/`, con:
  - su propio pom padre,
  - su propio Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`),
  - su carpeta `deployment/`,
  - su carpeta `docs/`.
- `inventory/docs/` queda reservada para documentación futura compartida entre los microservicios del inventario.
- El workflow de CI `build.yml` apunta solo a `catalog`. Se extiende cuando llegue un segundo microservicio.

## Consecuencias

- Cada microservicio se construye, prueba y versiona de forma independiente; no comparten pom padre.
- Agregar un microservicio implica crear su proyecto Maven completo y sumarlo al CI.
- Las decisiones propias de cada microservicio se documentan en su carpeta `docs/`; las que afectan a todo el repositorio, en `docs/` de la raíz.
