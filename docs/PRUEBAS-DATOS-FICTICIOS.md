# Pruebas y datos ficticios

Actualizado: 1 de diciembre de 2026. Registro de ejecuciones realizadas; no se repitieron pruebas para actualizar este documento.

## Instalación habitual y demostración

La instalación habitual de camerabox está en **http://127.0.0.1:8080/#/login**, con base persistente `tallermeco` en `127.0.0.1:3306`. cameraadmin conserva sus credenciales originales; el inicio de sesión ADMIN y el hash exacto se comprobaron tras actualizar V8–V10. No confundir con las instancias temporales.

```sh
# Demostración independiente, exclusivamente local y desechable:
python3 scripts/fixtures-orders-isolated.py
```

El proceso imprime su URL y la ruta privada del archivo de credenciales. Prepara tres talleres, cinco clientes, doce vehículos y cinco órdenes para mostrar alcance entre talleres, recepción pendiente, entrega interna, diagnóstico, fotos sintéticas, una cotización emitida de cuatro partidas y otra en borrador. Incluye los cinco roles; el mecánico está habilitado para diagnóstico. Las contraseñas se generan por ejecución y no se versionan.

Los nombres de acceso de demo son `cameraadmin@tallermeco.local`, `recepcion@example.invalid`, `asesor@example.invalid`, `mecanico@example.invalid` y `cliente1@example.invalid`. La cuenta cameraadmin de demo es independiente de la original. La base queda en tmpfs, limitada a localhost; Ctrl-C elimina su contenedor. La última demo se detuvo al restablecer la instalación habitual.

## Registro de validaciones

| Ejecución realizada | Resultado y alcance |
|---|---|
| Suite backend de reparación/cotización en MariaDB aislada | **56 aprobadas**, 0 fallos, errores u omitidas. Incluye seguridad, aislamiento, concurrencia de folios, migraciones y regresiones. Anterior al ajuste final de recepción. |
| Pruebas frontend Node | **23 aprobadas**, 0 fallos. Incluye reglas de cotización con centavos exactos y controles de rutas/roles. |
| Integraciones focalizadas finales | **3 aprobadas**, 0 fallos/errores: datos obligatorios y fotografía en alta multipart; edición ADMIN y rechazo de recepción; ciclo de trabajos/pagos/cancelación y salida efectiva solo al entregar. |
| PDF focalizado | **1 prueba aprobada** con varios escenarios: breve de una página y caso extenso de ocho. Revisión visual del diseño y bloque de autorización/firmas unido en la página siguiente cuando no cabe. |
| Compilación final | Vue/TypeScript/Vite y backend Java/Maven correctos. |
| Recorrido integral en navegador aislado | Recepción, evidencia sintética, responsable, entrega interna, aceptación del técnico, diagnóstico privado/resumen público, cotización emitida y descarga PDF comprobados. |
| Última revisión visual | Formulario de cinco secciones y ausencia de edición de ingreso para recepción comprobados. Reporte con desplazamiento horizontal en pantallas estrechas. |
| Instalación habitual | Inicio de sesión con credencial original cameraadmin, rol ADMIN, identidad/habilitación/hash intactos, migraciones V8–V10 correctas e interfaz actual servida en puerto 8080. |

Estos son resultados de ejecuciones distintas, no una nueva suite acumulada tras el último cambio. Las ejecuciones históricas de 30/41 pruebas backend y 14 frontend corresponden a incrementos anteriores; no representan el estado más reciente. No se afirma auditoría completa de accesibilidad, SMTP real ni despliegue de producción.

## Reproducción cuando sea necesaria

No es necesario repetir estas comprobaciones para consultar la entrega. Para cambios posteriores, los runners relevantes son:

- Backend aislado: `python3 scripts/test-orders-isolated.py` (contenedor local desechable; nunca reinicia la base original).
- Recepción focalizada: `python3 scripts/test-orders-isolated.py '-Dtest=RepairJourneyIntegrationTest#mandatoryReceptionInventoryAndInitialPhotographsAreAtomic+receptionEditingPrimaryHandoffAndDiagnosisAreVersionedAndPrivate,OrderFoundationsIntegrationTest#existingOrderLifecyclePaymentsCancellationAndInServiceRemainConsistent' package`.
- PDF: `.local/apache-maven-3.9.11/bin/mvn -o -B -f backend/pom.xml -Dtest=QuotationPdfTest test`; artefactos en `backend/target/pdf-qa/`, fuera de Git.
- Compilación frontend: `npm --prefix frontend run build`.

El cliente no debe acceder a diagnóstico interno, eventos internos ni borradores; recepción no puede editar ingreso guardado; personal ajeno y filtros no pueden cruzar talleres. Estas reglas están cubiertas por las comprobaciones backend indicadas; los guards frontend no sustituyen esas validaciones.
