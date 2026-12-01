# Frontend de TallerMeco

> Auditoría histórica anterior a la entrega de reparación/cotización. Para roles, recepción, diagnóstico, IVA, PDF y validaciones actuales consultar [estado V10](estado-del-proyecto.md) y [registro de pruebas](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones). Los pendientes de esta auditoría no equivalen al estado actual.

Auditoría del 3 de noviembre de 2026. Base Git inspeccionada: `0b0536b`. Las verificaciones de esta auditoría son históricas y no certifican un despliegue. La consulta de vehículos incorporada posteriormente se describe en [UC-CV-03](entrega-uc-cv-03.md#consulta-de-vehículos-por-vin-y-placa) y su evidencia, incluida la prueba manual comunicada por el usuario, en [pruebas funcionales](PRUEBAS-DATOS-FICTICIOS.md#registro-de-validaciones). La revisión de seguridad está en [Auditoría del orquestador](AUDITORIA-ORQUESTADOR.md); el contrato servidor en [Backend](BACKEND.md).

## Arquitectura y dependencias

Aplicación SPA Vue 3, escrita en TypeScript y componentes SFC, con Vue Router y estilos Tailwind. Vite compila los recursos que Spring Boot sirve en el despliegue conjunto. No hay SSR, Pinia, Axios, Vitest ni Vue Test Utils declarados en el manifiesto. La separación por dominios convive con vistas operativas que usan directamente el cliente compartido.

```mermaid
flowchart LR
    R[main.ts: router y guards] --> V[Vistas y componentes Vue]
    V --> F[Facades y API por dominio]
    V --> A[api.ts: fetch, sesión y CSRF]
    F --> A
    A --> B[Spring Boot /api]
    B --> D[(MariaDB)]
```

Fuentes: [package.json](../frontend/package.json), [configuración Vite](../frontend/vite.config.ts), [TypeScript](../frontend/tsconfig.json), [entrada y router](../frontend/src/main.ts).

| Paquete | Declarado | Instalado: `npm --prefix frontend ls --depth=0` |
| --- | --- | --- |
| Vue | `^3.5.0` | 3.5.43 |
| Vue Router | `^4.5.0` | 4.6.4 |
| TypeScript | `~5.9.3` | 5.9.3 |
| Vite | `^7.3.0` | 7.3.6 |
| Plugin Vue | `^6.0.0` | 6.0.9 |
| vue-tsc | `^3.1.0` | 3.3.11 |
| Tailwind / plugin Vite | `^4.1.0` | 4.3.3 / 4.3.3 |
| lucide-vue-next | `^0.468.0` | 0.468.0 |

Existe [package-lock.json](../frontend/package-lock.json). Versiones instaladas y rangos no prueban ausencia de avisos de seguridad; no se ejecutó análisis SCA contra un registro de vulnerabilidades.

## Organización real

```text
frontend/
  src/
    main.ts, App.vue, api.ts
    style.css, polish.css
    components/                  Icon, Badge, LoadingRows, Modal
      address/                   AddressFields
    views/                       Auth, Dashboard, Orders, OrderDetail,
                                 Records, Reports, Account
    modules/
      customers/                 api, facade, types, components, views
      vehicles/                  api, facade, types, components, views
      workshops/                 api, facade, types, components, views
      statuses/                  api, types, components, views
      shared/                    validation.ts, presentation.ts,
                                 ValidatedInput.vue
  package.json, package-lock.json, tsconfig.json, vite.config.ts
```

Clientes aporta listado, alta, formulario, selector y asociaciones a talleres. Vehículos separa el directorio administrativo de los vehículos personales. Talleres contiene formulario, listado y asignación de acceso. Estatus tiene catálogo y selector; no tiene carpeta facade. Las carpetas no representan módulos desplegables independientes.

Los clientes de dominio construyen parámetros, codifican búsquedas y delegan a `api()`. Algunas facades son simples adaptadores: [customerFacade.ts](../frontend/src/modules/customers/facade/customerFacade.ts) reexporta el cliente con alias de creación y actualización. No hay evidencia de un bus de eventos ni de una capa global de casos de uso.

## Vue, TypeScript y estado

Se usa Composition API con `<script setup lang="ts">`, `ref`, `computed`, `watch`, props y eventos tipados. [ValidatedInput](../frontend/src/modules/shared/ValidatedInput.vue) usa `defineModel`, `useId` y estado de interacción. [CustomerForm](../frontend/src/modules/customers/components/CustomerForm.vue) y [VehicleForm](../frontend/src/modules/vehicles/components/VehicleForm.vue) coordinan validación, estado `busy`, errores de campos y eventos hacia la vista.

La configuración activa `strict`, `noEmit`, resolución Bundler y objetivo ES2022. Sin embargo, [api.ts](../frontend/src/api.ts) conserva `Row = Record<string, any>` y `api<T = any>`; `Auth.vue` captura errores con `any`. El genérico de una respuesta no comprueba su estructura en ejecución. Reducir esos tipos gradualmente en límites sensibles es una recomendación, no una mejora implementada.

El estado global observado es `session = reactive({ user, loading })`, más una notificación reactiva y un token CSRF privado al módulo. Los formularios y listados gestionan estado local. No se hallaron usos de `localStorage` o `sessionStorage` en `frontend/src`. Esto no constituye una revisión de extensiones del navegador o código externo.

Buenas prácticas a conservar: datos derivados en `computed`, estado local mínimo, props/eventos tipados, claves estables, `import type` en contratos y reutilización de componentes. Las [guías Vue](../spec/Frontend/vue-best-practices.md) son instrucciones del proyecto, no una comprobación automática de que todo componente las cumple. No existe linter ni formateador global declarado en `package.json`.

## Router y navegación

[main.ts](../frontend/src/main.ts) crea `createWebHashHistory()`, importa vistas estáticamente y registra un guard global. En la primera navegación intenta `/auth/me`; el indicador local `loaded` evita repetir la consulta inicial. Cada llamada API aún depende de la sesión real del servidor.

| Ruta o grupo | Comportamiento observado |
| --- | --- |
| `/login`, `/register`, `/forgot`, `/reset` | Pantallas públicas de Auth |
| `/`, `/orders`, `/orders/:id`, `/account` | Requieren identidad; recepción queda restringida adicionalmente |
| `/customers`, `/customers/new` | ADMIN o RECEPTIONIST |
| `/vehicles` | ADMIN o RECEPTIONIST; otros se redirigen a `/my-vehicles` |
| `/my-vehicles` | Vista personal; backend diferencia CLIENT y MECHANIC |
| `/employees`, `/reports`, `/audit`, `/workshops`, `/statuses` | Guard exige ADMIN |
| `/inventory` | Guard excluye CLIENT y el guard de recepción también la redirige |
| Ruta desconocida | Redirección a `/` |

Recepción puede navegar a clientes, vehículos y cuenta. El servidor permite ciertos GET de talleres y estatus a recepción para alimentar formularios, aunque el router no permita sus pantallas administrativas: son límites distintos y coherentes con ese uso. Los guards consultan `user.role`; el servidor conserva además `roles`. Probar cuentas con varios roles antes de ampliar este modelo.

Los guards mejoran navegación; la autorización efectiva está en Spring Security y los servicios. En la auditoría inicial no se probaron navegación real en navegador, accesibilidad integral ni expiración visible de todos los componentes. Posteriormente el usuario confirmó la consulta de placa indicada en el registro de pruebas; los demás recorridos manuales siguen pendientes. El cliente limpia identidad ante 401, pero la limpieza de datos privados locales de cada vista no quedó demostrada.

## Comunicación HTTP, sesión y CSRF

[api.ts](../frontend/src/api.ts) usa `fetch('/api' + path)` con `credentials: 'same-origin'` y `cache: 'no-store'`. No almacena una contraseña ni un bearer token como estado persistente. El navegador administra la cookie de sesión.

1. Antes de una operación diferente de GET, obtiene `/api/auth/csrf` si falta token y añade el header devuelto por Spring.
2. JSON lleva `Content-Type: application/json`; `FormData` conserva el boundary del navegador.
3. Login envía formulario URL encoded con CSRF, renueva CSRF tras autenticar y obtiene identidad de `/auth/me`.
4. Logout renueva CSRF, envía POST y limpia sesión local tras éxito. Si falla, informa mediante notificación.
5. Ante 401, `api()` limpia sesión/CSRF y redirige salvo en la consulta inicial a `/auth/me`.
6. Los errores API son `ApiError(message, fields, status)`. No se reintenta automáticamente un 403 ni una escritura.

`uploadProfilePhoto()` es una ruta `fetch` independiente: incorpora credenciales, CSRF y limpieza ante 401, pero devuelve un `Error` común y no usa el formato completo de `ApiError`. Conviene unificar su contrato si se modifica este flujo.

Vite redirige `/api` a `TALLERMECO_API_TARGET` o a `http://127.0.0.1:8080`. Ese proxy es para desarrollo. El script dev enlaza a `127.0.0.1`. No se encontró configuración CORS abierta en el backend; el diseño observado funciona bajo el mismo origen.

## Formularios y validación

[validation.ts](../frontend/src/modules/shared/validation.ts) contiene reglas compartidas de nombres, contacto, fechas, CURP/RFC, dirección, VIN, placa, año y kilometraje. [presentation.ts](../frontend/src/modules/shared/presentation.ts) transforma presentación sin redefinir identidad persistida. `ValidatedInput` controla escritura y pegado, longitud y mensajes accesibles. La validación frontend es ayuda de interfaz; Java y las restricciones SQL vuelven a comprobar datos.

Los formularios revisados impiden doble envío con `busy`, muestran errores globales y por campo, y conservan versiones para cambios concurrentes. Clientes trabaja con contexto `workshopId`; los listados de clientes y vehículos solicitan páginas de diez. `AddressFields` consulta el catálogo postal del servidor. `Modal` usa diálogo nativo; existen comprobaciones textuales de su estructura en tests, sin sustituir una prueba de teclado en navegador.

En Auth, el token de reset procede directamente de `route.query.token`. Falta normalización frontend explícita de cadena única y formato; el servidor limita tamaño y verifica hash, vigencia y uso. Se registra como deuda de robustez, no como bypass confirmado.

## Seguridad frontend

| Clasificación | Evidencia | Alcance y recomendación |
| --- | --- | --- |
| Buena práctica | Búsqueda sin coincidencias de `v-html`, `innerHTML`, `outerHTML`, `insertAdjacentHTML`, `eval(` y `new Function` en `frontend/src` | Plantillas revisadas usan interpolación. No equivale a demostrar ausencia de todo XSS; mantener datos externos fuera de plantillas ejecutables. |
| Buena práctica | CSRF y `same-origin` en cliente central | Conservación y rotación comprobadas mediante mocks en la auditoría; consultar también la integración posterior en la guía de pruebas. |
| Buena práctica | Sin llamadas a almacenamiento web; test de almacenamiento | Sesión en memoria. La prueba de bundle lee un artefacto preexistente, según se explica abajo. |
| Riesgo potencial, media | `api<T>` acepta JSON sin validación de estructura | Contratos inconsistentes pueden propagarse a UI; validar respuestas críticas y reducir `any`. |
| Riesgo potencial, baja | Token query sin normalizar y manejo distinto en subida de perfil | Errores de interacción y diagnósticos inconsistentes; tipar y centralizar cuando se autorice. |
| No verificado | CSP, cookies y TLS recibidos realmente por navegador | La configuración servidor existe; verificar en despliegue aislado. |
| No verificado | Avisos de dependencias | Ejecutar SCA de lockfile y transitorias con acceso autorizado al registro, sin actualizar automáticamente. |

La [guía oficial de seguridad Vue](https://vuejs.org/guide/best-practices/security.html) fundamenta el uso de texto escapado y la prohibición de plantillas no confiables. La [guía local de seguridad](../spec/Frontend/vue-security.md) complementa el análisis. No introducir secretos en assets o variables `VITE_*`; no se inspeccionó el contenido de `.env`.

## Compilación y pruebas

Comandos habituales desde la raíz, documentados para desarrollo; la instalación no se ejecutó durante esta auditoría:

```sh
npm --prefix frontend ci
npm --prefix frontend run dev
npm --prefix frontend run build
node --test tests/auth-frontend.mjs tests/customer-validation.mjs tests/vehicle-status-validation.mjs
```

**Precaución operativa comprobada:** `run build` llama a `vue-tsc -b && vite build`; Vite configura `outDir: '../backend/src/main/resources/static'` y `emptyOutDir: true`. Por tanto reemplaza esa salida generada. En la auditoría se usó una salida alternativa y no se vació ese directorio.

| Verificación ejecutada | Resultado y límite |
| --- | --- |
| `npm --prefix frontend ls --depth=0` | Dependencias directas instaladas; comando terminó con 0. |
| `node --test tests/auth-frontend.mjs tests/customer-validation.mjs tests/vehicle-status-validation.mjs` | 3 archivos aprobados, 0 fallidos según el resumen del runner. No se atribuye una cuenta adicional de casos que el reporte no expone. |
| `./node_modules/.bin/vue-tsc --noEmit --incremental false -p tsconfig.json` desde frontend | Código 0, verificación de tipos sin salida ni instalación. |
| `./node_modules/.bin/vite build --outDir /tmp/tallermeco-auditoria-20261103/frontend --emptyOutDir false` desde frontend | Código 0; 92 módulos. JS 244.68 kB / gzip 81.68 kB; CSS 43.88 kB / gzip 11.22 kB. No es una medición de rendimiento de usuarios. |

Auth usa `fetch` simulado; su comprobación de bundle lee `backend/src/main/resources/static/assets` preexistente. Para contrastar también el build nuevo, se verificó por separado ausencia de `localStorage` y `sessionStorage` en los assets JS de `/tmp`. Ninguna de estas pruebas autentica contra una base real. Algunos tests de vehículos inspeccionan texto de componentes y rutas; no montan componentes Vue.

## Recomendaciones prioritarias

1. Ejecutar en entorno aislado el flujo navegador–API: login/logout, expiración, 401/403, CSRF, roles y acceso a talleres ajenos.
2. Incorporar posteriormente comprobación de dependencias y pruebas de componentes/guards que ejerciten comportamiento, manteniendo los scripts actuales hasta acordar cambios.
3. Reducir `any`, normalizar query de reset y revisar limpieza de datos privados en vistas ante expiración.
4. Medir antes de añadir lazy loading; las rutas importan estáticamente todas las vistas. No hay un problema de rendimiento demostrado por este hecho.
5. Mantener estilos y convenciones existentes; instalar Pinia, Axios o un linter requiere una decisión de alcance separada.
