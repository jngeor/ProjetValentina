# Convenciones del repositorio

## Rama `main`

- `main` está protegida: solo recibe cambios por Pull Request.
- Las PR se integran con **squash merge**: cada PR queda como un único commit en `main`, cuyo mensaje es el título de la PR.

## Ramas

Formato: `<prefijo>/PV-<número>`

| Prefijo     | Tipo de commit asociado |
|-------------|-------------------------|
| `feature/`  | `feat`                  |
| `fix/`      | `fix`                   |
| `docs/`     | `docs`                  |
| `test/`     | `test`                  |
| `refactor/` | `refactor`              |
| `build/`    | `build`                 |
| `chore/`    | `chore`                 |

Ejemplos: `feature/PV-01`, `fix/PV-07`.

## Mensajes de commit

Formato: `tipo(PV-<número>): descripción`

Ejemplo: `feat(PV-01): add app-service module`

### Tipos

| Tipo       | Uso |
|------------|-----|
| `feat`     | Funcionalidad nueva, aunque incluya su contrato, sus tests y su documentación |
| `fix`      | Corrección de un error, en código o en un documento ya mergeado |
| `docs`     | Solo documentación: `docs/`, ADRs, contratos que todavía no tienen código, README |
| `test`     | Solo tests, sin cambiar el código probado |
| `refactor` | Cambio de código que no cambia el comportamiento |
| `build`    | POM, Dockerfiles, CI y `deploy/` |
| `chore`    | Mantenimiento del repo: `.gitignore`, `.editorconfig`, versiones de herramientas |

### Descripción

- Se escribe en **inglés**.
- Empieza en **minúscula**.
- **No** termina en punto.
- La primera línea completa (`tipo(PV-XX): descripción`) tiene **como máximo 72 caracteres**.

## Pull Requests

- El título de la PR sigue el mismo formato que los mensajes de commit.
- El ticket (`PV-<número>`) del título de la PR y de cada commit debe ser el mismo que el de la rama.
- El tipo del título de la PR debe corresponder al prefijo de la rama, según la tabla de [Ramas](#ramas).
- Cada PR debe pasar estas validaciones automáticas (GitHub Actions):
  1. Nombre de la rama.
  2. Título de la PR (formato, ticket y tipo).
  3. Mensajes de todos los commits de la PR (formato y ticket), excepto los commits de merge.
  4. Build y tests (`mvn verify`).
