# 0002. `catalog` como servicio de datos maestros

- Estado: Aceptada
- Fecha: 2026-12-19

## Contexto

`catalog` nació dentro de `inventory/` (ADR 0001), con productos, categorías y unidades de medida.
También va a contener otros catálogos, como marcas, almacenes, proveedores y clientes, que usarán
además compras, ventas y contabilidad. No se quiere fragmentar el sistema en muchos microservicios.

## Decisión

- `catalog` es el servicio de **datos maestros** de todo el ERP y contiene solo catálogos.
- Los movimientos de inventario van en **otro microservicio**.
- `catalog` pasa de `inventory/catalog/` a `catalog/`, en la raíz del repositorio.
- El `groupId` y el paquete base pasan de `pe.valentina.inventory.catalog` a `pe.valentina.catalog`.
- No cambian las rutas de la API, la base de datos ni los `artifactId`.

## Consecuencias

- Reemplaza la ubicación de `catalog` indicada en el ADR 0001; el resto de ese ADR sigue vigente.
- Quien ya tenga el proyecto clonado debe abrir `catalog/pom.xml` en el IDE, volver a abrir la colección
  desde `catalog/bruno/` y mover su `application-local.yaml`, que no está en git, a la nueva ruta.
