# Documentación de TallerMeco

Estado vigente al **1 de diciembre de 2026**: [entrega académica V1–V10](estado-del-proyecto.md), [pruebas realizadas](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones) y [arranque local con cameraadmin original](../README.md#ejecución-local-en-camerabox). Los documentos de incrementos V6/V7 y las auditorías anteriores son antecedentes; no describen por sí solos las funciones actuales de reparación y cotización.

## Guía de lectura

| Documento | Para qué sirve |
|---|---|
| [Entrega UC-CV-03](entrega-uc-cv-03.md) | Estatus, consulta por VIN y placa, relaciones, permisos y migración V7. |
| [Pruebas funcionales con datos ficticios](PRUEBAS-DATOS-FICTICIOS.md) | Demostración aislada de cinco roles y resultados reales: 56 backend, 23 frontend y comprobaciones finales focalizadas. |
| [Frontend](FRONTEND.md) · [Backend](BACKEND.md) | Auditorías históricas de arquitectura; consultar el estado V10 para los flujos incorporados después. |
| [Entrega UC-CV-02 en tablas](entrega-uc-cv-02.md) | Funciones, archivos, pruebas ejecutadas, operación y límites comprobados. |
| [Administración de clientes y talleres](administracion-clientes-talleres.md) | Contratos, permisos, formatos, migración V6 y verificaciones del incremento. |
| [Estado del proyecto](estado-del-proyecto.md) | Estado actual V10: recepción, permisos, diagnóstico, cotización/IVA, PDF, evidencias y límites. |
| [Direcciones por código postal](direcciones-codigo-postal.md) | Autollenado, catálogo SEPOMEX, API interna y mantenimiento. |
| [Modelo de datos](modelo.md) | Entidades, relaciones y reglas de integridad de inventario, pagos y reportes. |
| [Fase 2 — TallerMeco](FASE%202%20%E2%80%94%20TallerMeco.md) | Alcance, requisitos y decisiones de la fase de autenticación y clientes. Su lista de avance inicial se conserva como antecedente; el estado actual está en el reporte anterior. |
| [Modelo de clientes y talleres](Astra%20%E2%80%94%20P2-02%20Modelo%20de%20clientes%20y%20talleres.md) | Diseño del registro, duplicados, asociación multitaller y persistencia de clientes. |

## Diagramas técnicos

| Diagrama V7 del 8 de octubre de 2026 | HTML autónomo (abrir localmente) | SVG (vista en GitHub) |
|---|---|---|
| Arquitectura | [HTML](diagrams/architecture/architecture.html) | [SVG](diagrams/architecture/architecture.svg) |
| Autenticación y alcance | [HTML](diagrams/authentication/authentication.html) | [SVG](diagrams/authentication/authentication.svg) |
| Registro y administración de clientes | [HTML](diagrams/customer-registration/customer-registration.html) | [SVG](diagrams/customer-registration/customer-registration.svg) |
| Modelo de datos | [HTML](diagrams/data-model/data-model.html) | [SVG](diagrams/data-model/data-model.svg) |
| Catálogos y transiciones | [HTML](diagrams/status-catalogs/status-catalogs.html) | [SVG](diagrams/status-catalogs/status-catalogs.svg) |
| Registro y administración de vehículos | [HTML](diagrams/vehicle-registration/vehicle-registration.html) | [SVG](diagrams/vehicle-registration/vehicle-registration.svg) |
| Índice de diagramas | [HTML](diagrams/index.html) | Seis archivos SVG versionados |

Los HTML incluyen el diagrama y sus tablas sin librerías, fuentes ni scripts externos. GitHub muestra su código; descargarlos o clonar el repo permite abrirlos directamente en el navegador. Los SVG se previsualizan en GitHub.

**Límite de estos diagramas:** son antecedentes V7 y no se regeneraron para V8–V10. Las órdenes nuevas sí tienen taller propio y folio; existen SERVICE_ADVISOR, capacidad de diagnóstico, fotografías, entrega interna y cotizaciones. El modelo vigente está en [modelo de datos](modelo.md) y los permisos en el [README](../README.md#cinco-roles-y-alcance). Algunos controladores antiguos conservan SQL directo mediante `Store`.

Para conocer qué está cerrado y qué falta, usa el [reporte de avance](estado-del-proyecto.md). Para instrucciones de arranque, revisa el [README principal](../README.md).
