# TallerMeco

Sistema escolar de gestión de talleres mecánicos: clientes, vehículos y órdenes desde recepción hasta entrega, diagnóstico y cotización comercial.

**Entrega académica actualizada al 1 de diciembre de 2026, integrada en `main`.** Vue 3, TypeScript y Vite; Java 21, Spring Boot/Security, JDBC, MariaDB y Flyway V1–V10. [Estado y límites](docs/estado-del-proyecto.md) · [Pruebas realizadas](docs/PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones).

## Funcionalidades implementadas

- Clientes y talleres: alta, ficha, edición, asociaciones, estatus, dirección SEPOMEX y fotografías de clientes/banners.
- Vehículos: directorio paginado por taller, consulta por VIN o placas, VIN único y estado `inService` derivado de órdenes abiertas. Las placas pueden repetirse entre vehículos.
- Órdenes vinculadas persistentemente a taller, cliente y vehículo; filtros e historial por esos recursos. Folios automáticos, únicos e inmutables, como `TM-001-2026-000001`, con consecutivo anual por taller protegido bajo concurrencia.
- Recepción en cinco secciones: cliente/vehículo; inventario y condiciones; servicio solicitado; evidencia fotográfica; control de recepción. Incluye kilometraje, placas del vehículo, tipo, gato, refacción y desperfectos sí/no con descripción. El receptor y la entrada se registran automáticamente; la salida efectiva se registra al entregar al cliente, independientemente de la entrega interna.
- Fotos PNG/JPEG con validación de contenido y acceso autorizado; el formulario permite adjuntarlas durante el registro inicial. Solo ADMIN puede editar posteriormente los datos de ingreso.
- Responsable habilitado para diagnóstico, asignación dentro del taller, entrega interna y confirmación del técnico; diagnóstico privado separado del resumen comercial visible al cliente.
- Cotizaciones con partidas de refacción, mano de obra u otros conceptos; cantidad, precio, subtotal, IVA, total MXN y vigencia. Borrador editable y emisión inmutable con instantánea comercial, incluido el correo del cliente.
- PDF comercial con identidad del taller, fechas en español, tabla con encabezados repetidos, totales, condiciones, paginación y bloque unido de autorización y firmas físicas. Una cotización breve cabe en una hoja; las extensas continúan en varias.
- Trabajos, inventario, consumos/devoluciones, pagos/reembolsos, cancelación, historial y auditoría conservados.

## Cinco roles y alcance

| Rol | Capacidades principales |
|---|---|
| `ADMIN` | Administración global, edición de ingreso, personal/capacidad de diagnóstico, órdenes y cotizaciones. |
| `RECEPTIONIST` | Registra y consulta órdenes de talleres autorizados y fotos iniciales; asigna responsables, registra entrega interna y elabora/emite cotizaciones. No edita datos de ingreso después de guardar. |
| `SERVICE_ADVISOR` | Consulta órdenes de talleres autorizados; asigna responsables y registra entrega interna. No elabora cotizaciones ni edita ingreso. |
| `MECHANIC` | Consulta órdenes asignadas dentro de sus talleres y registra trabajos. Con capacidad explícita de diagnóstico, el responsable confirma recepción y diagnostica; los técnicos habilitados y asignados pueden elaborar/emitir cotizaciones. |
| `CLIENT` | Solo sus vehículos, órdenes, fotos, datos de ingreso, resumen comercial y cotizaciones emitidas. Sin diagnóstico interno ni borradores. |

Los permisos efectivos se comprueban en backend. Se mantienen sesiones, CSRF, auditoría y aislamiento por taller; la interfaz acompaña esos controles.

## Ejecución local en camerabox

Requiere el entorno ya preparado: Java 21, Node.js/npm, Podman Compose, Maven en `.local/`, dependencias frontend y `.env` privado.

```sh
./scripts/app-start.sh
# Tras la primera actualización del esquema, aplicar permisos de las tablas nuevas:
python3 scripts/db-grants-p2.py
```

Abrir **[http://127.0.0.1:8080/#/login](http://127.0.0.1:8080/#/login)**. La instalación habitual usa `tallermeco-db`, base `tallermeco` en `127.0.0.1:3306`, persistida en `.local/mariadb`. `cameraadmin@tallermeco.local` conserva su contraseña original; su acceso ADMIN y hash intacto fueron comprobados. `ADMIN_INITIAL_PASSWORD` solo crea el administrador cuando no existe ningún usuario; no cambia contraseñas existentes.

Detener: `./scripts/app-stop.sh`. Respaldo: `./scripts/db-backup.sh`. No ejecutar `db-init.py` sobre la base existente. El alta manual desde cero con ese inicializador aún requiere resolver el baseline Flyway; no se presenta como instalación automática completa.

Para una **demostración independiente con datos ficticios**, ejecutar `python3 scripts/fixtures-orders-isolated.py`. Imprime otra URL y credenciales temporales privadas para los cinco roles; usa una base desechable en tmpfs y no comparte cameraadmin con la instalación habitual. Ctrl-C la detiene. No utilizar sus credenciales ni su puerto para acceder a la base original.

## Evidencia de validación

Ejecuciones ya realizadas, sin repetir suites para esta actualización documental:

| Comprobación | Resultado |
|---|---|
| Suite backend aislada previa al último ajuste de recepción | 56 aprobadas; 0 fallos, errores u omitidas. |
| Pruebas Node frontend | 23 aprobadas; 0 fallos. |
| Últimos campos, fotos iniciales, permisos de edición y salida efectiva | 3 pruebas de integración focalizadas aprobadas. |
| PDF breve y multipágina | Prueba focalizada aprobada; documento breve de una página y caso extenso de ocho, con firmas unidas y revisión visual. |
| Compilaciones y recorrido | Frontend/backend compilados; recorrido por recepción, técnico y emisión/descarga comprobado. Acceso original cameraadmin y migraciones V8–V10 verificados en la instalación habitual. |

Los conteos corresponden a ejecuciones diferentes: no representan una suite completa nueva después del último ajuste. [Detalle y reproducción](docs/PRUEBAS-DATOS-FICTICIOS.md).

## Límites actuales

No incluye facturación fiscal, firma electrónica, cambio automático de estado por firma física ni envío automático de cotizaciones por correo. Los descuentos y la política contable de costeo no están definidos. Las órdenes históricas sin taller inequívoco se conservan sin atribuciones inventadas y solo son accesibles a ADMIN. No se afirma preparación para producción.

## Documentación

- [Estado actual y evidencia en el código](docs/estado-del-proyecto.md).
- [Pruebas y demostración local](docs/PRUEBAS-DATOS-FICTICIOS.md).
- [Modelo de datos y reglas V1–V10](docs/modelo.md).
- [Índice de documentación y antecedentes](docs/README.md). Los documentos de V6/V7 y diagramas anteriores se identifican como históricos; no sustituyen el estado actual.

Credenciales, `.env`, bases de datos, respaldos y fotografías privadas están excluidos de Git. La entrega se ejecuta localmente en camerabox; no requiere desplegar en cameraserver.
