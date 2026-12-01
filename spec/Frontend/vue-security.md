---
name: tallermeco-vue-security
version: 1.0.0
language: es
scope: frontend-security
reviewed: 2026-10-27
---

# TallerMeco — Seguridad frontend con Vue 3

## 1. Propósito y frontera de confianza

Esta guía cubre riesgos de la **interfaz Vue** y su integración con Spring Boot. No sustituye `../Skills/skills.md` para seguridad en servidor ni implica que se haya auditado el backend. **DEBE** = control necesario; **DEBERÍA** = recomendación dependiente del riesgo; **PUEDE** = alternativa justificada. Seguirla no equivale a demostrar ausencia de vulnerabilidades.

**Regla central:** el navegador es un cliente no confiable. Vue Router, validaciones HTML, botones ocultos y restricciones visuales no proporcionan autorización. Spring Boot debe validar identidad, roles, propiedad del recurso y todas las entradas en **cada solicitud** según el contrato.

## 2. Estado observado en archivos compartidos

- `frontend/src/api.ts` exporta `session = reactive(...)`, usa `fetch('/api' + path, { credentials: 'same-origin', cache: 'no-store' })` y solicita token/header CSRF a `/api/auth/csrf` para operaciones distintas de GET.
- `login()` hace POST, renueva CSRF tras autenticación y luego solicita `/auth/me`. `api()` limpia sesión y redirige ante 401. `logout()` pide CSRF y llama a `/auth/logout`.
- `uploadProfilePhoto()` usa `fetch` específico con CSRF; merece comprobar uniformidad de errores y políticas de subida.
- `main.ts` hace `beforeEach()` y aplica reglas de navegación para roles; los roles declarados en `api.ts` son `ADMIN`, `RECEPTIONIST`, `MECHANIC` y `CLIENT`.
- `Auth.vue` usa interpolación escapada `{{ ... }}`, entradas con etiquetas y atributos HTML, `ValidatedInput`, y token de reset procedente de `route.query.token`.
- **Sin verificar:** flags `HttpOnly`/`Secure`/`SameSite` de cookies, protecciones Spring, expiración/revocación, contenido de respuestas HTTP, almacenamiento real en producción, validación de archivos y pruebas automatizadas.

## 3. Reglas obligatorias contra XSS y contenido no confiable

1. **Nunca** compilar o ejecutar una plantilla Vue construida con texto de usuario o contenido externo. Solo código de plantilla controlado por desarrolladores.
2. Preferir `{{ value }}` o `v-text` para texto externo: Vue escapa contenido en el contexto de texto. Evitar `v-html`, `innerHTML`, `outerHTML`, `insertAdjacentHTML` con entradas no confiables. Si un requisito exige HTML enriquecido, diseñar sanitización contextual y revisión expresa; no improvisar un sanitizador con regex.
3. Validar las URL externas en su **destino y esquema** antes de vincular `:href`, redireccionar o incrustar recursos. Usar allowlist de protocolos/dominios según caso; bloquear `javascript:` y destinos no esperados. Validar además en servidor si la URL se persiste o afecta a terceros.
4. No ejecutar expresiones construidas con datos externos mediante `eval`, `Function`, atributos de evento dinámicos o bibliotecas que interpreten HTML/JS.
5. Usar `textContent` y APIs seguras cuando haga falta manipulación del DOM; evitar que librerías de terceros creen un canal XSS.

**Ejemplo preferido:**

```vue
<template>
  <p>{{ serverMessage }}</p>
</template>
```

**Evitar:** `v-html="serverMessage"` con mensajes recibidos de APIs o formularios.

## 4. Sesión, cookies y CSRF

- Mantener `credentials: 'same-origin'` para las peticiones actuales del cliente, según el despliegue existente, y conservar la obtención/inclusión del token CSRF donde el backend lo exige. No cambiar a tokens en `localStorage` por conveniencia sin diseñar riesgos.
- `SameSite` es defensa adicional, **no** un sustituto universal del token CSRF para el flujo actual. El estado y permisos de sesión deben verificarse en Spring Boot.
- Revisar flujos 401 (sesión inválida) y 403 (acceso denegado) sin confundirlos; no exponer información privada al perder la sesión. No asumir que cualquier 403 significa CSRF expirado.
- Tras login/logout, verificación de sesión y operaciones sensibles, mantener coherencia entre estado reactivo del cliente y estado real del servidor. Si el token CSRF deja de ser válido, diseñar recuperación/reintento **solo cuando sea seguro y sin repetir operaciones no idempotentes a ciegas**.
- No registrar contraseñas, cookies, tokens CSRF ni credenciales en consola, errores, telemetría o pruebas.

## 5. Autorización y navegación

- Guards de Vue Router: UX y navegación. **Toda** operación sensible debe autorizarse en backend por usuario, rol, taller/tenant y objeto según reglas del dominio.
- Para cambios de roles, revisar en conjunto `main.ts`, endpoints y Spring Security. No asumir que ocultar `/reports` o `/customers` impide el acceso directo a `/api/...`.
- Denegar por defecto en el servidor. Validar casos anónimos, rol insuficiente y acceso a registros de otros usuarios/talleres.

## 6. Validación de entradas y APIs

- El frontend valida formato, longitud y campos requeridos para ayudar al usuario, pero el servidor vuelve a verificar longitud, tipos, permisos y reglas de negocio.
- Tratar JSON de API como `unknown` hasta comprobar contrato cuando el dato sea crítico; `api<T>()` tipa en compilación, **no valida en ejecución**.
- Evitar propagar mensajes arbitrarios de error de servidor hacia HTML enriquecido, enlaces no confiables o consola con datos sensibles.
- Verificar `route.query.token` como cadena válida antes del reset; Spring debe verificar vigencia, vinculación a cuenta y uso único según diseño.
- Proteger archivos subidos en servidor (tamaño, MIME real, permisos, almacenamiento, extensión/nombre, procesamiento seguro). Los atributos `accept` del navegador no son controles de seguridad suficientes.

## 7. Vite, dependencias y secretos

- Nunca insertar claves de API privadas, contraseñas, tokens o secretos en código Vue, `public/`, bundles, logs o variables prefijadas `VITE_`. **Vite expone las variables `VITE_*` al bundle del navegador**.
- `.env` fuera de Git cuando incluya secretos; `.env.example` sin datos sensibles. Confirmar `.gitignore` antes de nuevas variables; no imprimir archivos con credenciales en revisiones.
- Revisar dependencias afectadas (parches de seguridad, changelogs, compatibilidad y lockfile) sin actualizaciones mayores automáticas.
- Considerar políticas CSP y cabeceras HTTP en el servidor cuando el despliegue lo requiera. La CSP complementa, no reemplaza, el control de XSS.

## 8. Lista de verificación para agentes (según alcance)

| Riesgo/cambio | Comprobación sugerida |
| --- | --- |
| Texto o URL externos | Interpolación escapada; no plantillas no confiables; protocolos/destinos válidos |
| Formulario | Validación UI y backend; errores seguros; no doble envío |
| Login, reset, logout | CSRF, sesión, rotación/expiración según backend, 401/403, no exposición de secretos |
| Rutas restringidas | Guard UX + autorización servidor por rol y recurso |
| API y archivos | Cliente coherente, fallos HTTP, validación de tipo/tamaño/contenido en backend |
| Configuración | Sin secretos en `VITE_*`, Git, HTML, logs, ni capturas |
| Verificación | Build + pruebas de comportamiento + permisos relevantes; declarar explícitamente lo no comprobado |

### Hallazgos conocidos para seguimiento (NO vulnerabilidades confirmadas)

1. `api.ts`: tipos amplios (`Row = Record<string, any>`, `api<T = any>`) y tratamiento de 401; considerar revisar 403 y expiración CSRF al trabajar en esa capa.
2. `main.ts`: guards por rol y rutas con imports estáticos; autorización de backend aún no verificada.
3. `Auth.vue`: `catch(e:any)`; el token de reset de `route.query.token` se utiliza sin normalización visible. Revisar también validación de contraseña del backend.
4. `uploadProfilePhoto()`: ruta de `fetch` independiente; verificar mismas políticas de errores/CSRF y validación del contenido en servidor.

Estos puntos son un backlog de inspección, **no** tareas autorizadas, parches realizados ni pruebas de explotación.

## 9. Fuentes originales (consultadas el 2026-10-27)

- Vue, Security: https://vuejs.org/guide/best-practices/security.html
- OWASP, Cross Site Scripting Prevention: https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html
- OWASP, Authorization Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html
- OWASP, CSRF Prevention: https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html
- Vite, Env Variables and Modes: https://vite.dev/guide/env-and-mode.html
- Vue Router, Navigation Guards: https://router.vuejs.org/guide/advanced/navigation-guards.html
