# Estado del proyecto

Actualizado: **1 de diciembre de 2026**. Entrega académica integrada en `main`; alcance implementado hasta Flyway V10. Este reporte describe funcionalidad y evidencia real, sin certificar producción.

## Resumen de avance

| Entregable | Estado y evidencia |
|---|---|
| Sesión y cinco roles | Implementado: ADMIN, RECEPTIONIST, SERVICE_ADVISOR, MECHANIC y CLIENT. [Seguridad](../backend/src/main/java/mx/tallermeco/config/SecurityConfig.java). |
| Clientes, talleres y vehículos | Implementados: asociaciones, estatus, SEPOMEX, imágenes y directorios con consulta VIN/placa, alcance y `inService`. [Clientes](../backend/src/main/java/mx/tallermeco/customer/), [vehículos](../backend/src/main/java/mx/tallermeco/vehicle/). |
| Órdenes y folios | Taller/cliente/vehículo persistentes, filtros e historial; folio anual por taller inmutable y resistente a concurrencia. [WorkshopService](../backend/src/main/java/mx/tallermeco/workshop/WorkshopService.java), [OrderFolios](../backend/src/main/java/mx/tallermeco/workshop/OrderFolios.java). |
| Recepción completa | Kilometraje, placas reutilizadas del vehículo, tipo, gato/refacción, desperfectos y descripción, servicio, receptor autenticado y entrada automática, fotos iniciales. Edición posterior exclusiva de ADMIN. Salida efectiva separada de entrega interna y cancelación. [Formulario](../frontend/src/views/Orders.vue), [V10](../backend/src/main/resources/db/migration/V10__reception_inventory_and_delivery.sql). |
| Entrega interna y diagnóstico | Asignación de técnico del taller habilitado, entrega y confirmación del responsable; diagnóstico privado y resumen comercial separados. [RepairFlowService](../backend/src/main/java/mx/tallermeco/workshop/RepairFlowService.java). |
| Fotografías de órdenes | Almacenamiento seguro PNG/JPEG y acceso por orden, incluidas fotos durante recepción inicial. [OrderPhotoService](../backend/src/main/java/mx/tallermeco/workshop/OrderPhotoService.java). |
| Cotización e IVA | Partidas, redondeo monetario, subtotal, IVA, total, vigencia, borrador editable y emisión inmutable con instantánea y correo del cliente. [QuotationService](../backend/src/main/java/mx/tallermeco/workshop/QuotationService.java). |
| PDF comercial | Diseño institucional, español, tabla repetida, paginación natural y autorización/firmas físicas en bloque unido. [QuotationPdf](../backend/src/main/java/mx/tallermeco/workshop/QuotationPdf.java). |
| Trabajos, inventario y pagos | Conservados y comprobados en regresión de ciclo, consumos/devoluciones, cobros, cancelación e historial; totales compatibles con cotización emitida e IVA. |
| Privacidad | Backend valida taller, propiedad y asignación. Cliente solo ve sus datos comerciales y cotizaciones emitidas; nunca diagnóstico interno ni borradores. |
| Instalación habitual | Activa en `127.0.0.1:8080`, base persistente `tallermeco` en puerto 3306; V8–V10 aplicadas con respaldo previo y permisos de tablas nuevas. cameraadmin conserva identidad, contraseña, hash y rol ADMIN; login original comprobado. |

Los permisos detallados de cada rol y el arranque se describen en el [README principal](../README.md). La demo aislada usa otro puerto y credenciales propias; no reemplaza la instalación habitual.

## Validación ejecutada

- Suite backend aislada: **56 aprobadas**, antes de los últimos campos de recepción.
- Frontend Node: **23 aprobadas**. Son pruebas de reglas/estructura; no equivalen a cobertura visual completa.
- Última recepción: **3 integraciones focalizadas aprobadas** para campos/fotos iniciales, edición ADMIN frente a recepción y entrega/cancelación con salida efectiva.
- PDF: prueba focalizada aprobada, caso breve de una página y extenso de ocho con revisión visual de firmas sin separación.
- Frontend y backend compilan; recorrido recepción → entrega interna → aceptación → diagnóstico → cotización emitida y descarga verificado. Migraciones comprobadas sobre esquema nuevo y anterior representativo en la validación de fundamentos.

No se repitieron suites completas después de los últimos ajustes ni para esta actualización documental. [Registro de validaciones](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones).

## Limitaciones vigentes

- Sin factura fiscal, firma electrónica o envío automático de cotizaciones por correo. Firmar físicamente no modifica estados del sistema.
- Sin descuentos ni política contable completa de costeo. Los reportes operativos no constituyen contabilidad fiscal.
- Órdenes históricas con taller desconocido quedan sin asociación inventada y restringidas a ADMIN; inventarios históricos desconocidos permanecen nulos.
- El inicializador manual `db-init.py` no completa el baseline Flyway de una instalación desde cero. El arranque documentado corresponde a camerabox preparado; la demo sí prepara su esquema desechable.
- Los diagramas y auditorías V6/V7 son antecedentes y no se regeneraron para V8–V10. No se realizó una auditoría integral de accesibilidad ni preparación de producción.
- Flyway advierte que MariaDB 12.3 es posterior a su rango probado; las migraciones e integraciones locales utilizadas pasaron.
