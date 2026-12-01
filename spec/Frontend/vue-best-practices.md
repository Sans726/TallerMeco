---
name: tallermeco-vue-best-practices
version: 1.0.0
language: es
scope: frontend
reviewed: 2026-10-27
---

# TallerMeco — Buenas prácticas Vue 3 + TypeScript

## 1. Propósito y alcance

Guía operativa para **desarrollar y revisar** el frontend real de TallerMeco. Complementa `../Agents/AGENTS.md`, `../Orquestador/orquestador.md` y `vue-security.md`. No cambia el producto ni da permiso para refactorizar sin solicitud. **DEBE** = regla obligatoria del proyecto; **DEBERÍA** = recomendación contextual; **PUEDE** = opción justificada. No confundir una recomendación oficial con un requerimiento funcional.

### Base observada (no inventar versiones instaladas)

- `frontend/package.json`: `vue ^3.5.0`, `typescript ~5.9.3`, `vue-router ^4.5.0`, `vite ^7.3.0`, `tailwindcss ^4.1.0`, `@vitejs/plugin-vue ^6.0.0`, `vue-tsc ^3.1.0`, `lucide-vue-next ^0.468.0`.
- Scripts declarados: `npm --prefix frontend run dev` y `npm --prefix frontend run build` (`vue-tsc -b && vite build`). No se identificaron scripts `lint` ni `test` en `package.json` compartido.
- Organización observada: `frontend/src/main.ts`, `App.vue`, `api.ts`, `views/`, `components/` y `modules/{customers,vehicles,workshops,statuses,shared}`. Los dominios tienen combinaciones de `api/`, `facade/`, `types/`, `components/`, `views/`.
- `main.ts` define Vue Router con `createWebHashHistory()`, rutas y guards; `api.ts` concentra sesión reactiva, peticiones, CSRF y respuestas 401. Hay pantallas de autenticación en `views/Auth.vue`.
- No se ha inspeccionado todo el código ni ejecutado pruebas. Lo anterior son observaciones de archivos compartidos, no una auditoría completa.

## 2. Convenciones de componentes (DEBE)

1. Para componentes nuevos, usar SFC `.vue` con `<script setup lang="ts">`, salvo una excepción compatible con el módulo actual.
2. Definir responsabilidad clara por componente; mantener la lógica de negocio y llamadas HTTP en las capas de dominio existentes cuando correspondan. No mover toda la lógica a composables indiscriminadamente.
3. Definir `props` y eventos mediante `defineProps` / `defineEmits` tipados; las propiedades mutan en el padre mediante eventos/`v-model`, no por mutación directa de props.
4. Utilizar `:key` estable y único en `v-for`; no mezclar `v-if` y `v-for` en el mismo nodo para filtrar: preferir una lista computada.
5. Nombres descriptivos de varias palabras para **nuevos** componentes (excepto `App.vue`); no renombrar los existentes `Icon.vue`, `Badge.vue` o `Modal.vue` en tareas ajenas.
6. Reutilizar los componentes `ValidatedInput.vue`, `components/address/AddressFields.vue`, modales y elementos compartidos cuando sus contratos encajen, sin crear duplicados por costumbre.
7. Formatear plantillas legiblemente en cambios donde realmente se editen; no reformatear todo `Auth.vue` solo por estilo.

### Ejemplo mínimo

```vue
<script setup lang="ts">
const props = defineProps<{ title: string; pending?: boolean }>()
const emit = defineEmits<{ confirm: [] }>()
</script>

<template>
  <button type="button" :disabled="props.pending" @click="emit('confirm')">
    {{ props.title }}
  </button>
</template>
```

## 3. Estado y reactividad (DEBE)

- Usar `ref` para valores primitivos/estados locales, `computed` para datos derivados y `reactive` cuando beneficie objetos cohesionados; evitar valores duplicados que pueden divergir.
- Usar `watch` / `watchEffect` para efectos necesarios, no para reemplazar un `computed`; limpiar listeners y suscripciones al desmontar.
- Gestionar estados observables de carga, vacío, error y éxito en peticiones relevantes. Evitar doble envío y actualizaciones de UI obsoletas cuando existan solicitudes concurrentes.
- Conservar la sesión reactiva existente de `api.ts` mientras el alcance no justifique otra solución. **No instalar Pinia** por defecto: no aparece entre las dependencias actuales.

## 4. Organización por dominio (DEBE)

- Mantener límites existentes: `api/` habla con `/api` mediante el cliente común; `facade/` coordina operaciones del dominio si es útil; `types/` define modelos de datos y contratos; `components/` implementa UI reutilizable; `views/` compone pantallas y flujos.
- Evitar llamadas a `fetch()` dispersas cuando `frontend/src/api.ts` ya aporta credenciales, CSRF y manejo de 401. Si una operación especial requiere `fetch`, conservar las mismas garantías y documentar la excepción.
- Usar `import type` y tipos explícitos en límites. Preferir `unknown` y validación a nuevos `any` en entradas externas; tipos TypeScript **no validan** los datos recibidos en ejecución.
- Mantener consistencia con los contratos Spring Boot existentes antes de cambiar endpoints, DTO o mensajes.

## 5. Vue Router y navegación

- Declarar rutas y guards de manera clara, sin asumir que controlan acceso a datos en el servidor. Revisar roles `ADMIN`, `RECEPTIONIST`, `MECHANIC` y `CLIENT` frente a reglas backend confirmadas.
- DEBE mantenerse la verificación de `/auth/me` y el manejo correcto de sesión al modificar flujo de acceso; una respuesta 401 no debe dejar datos privados visualmente accesibles.
- DEBERÍA evaluarse `() => import('./views/...vue')` en rutas cuando la medición de bundle y el alcance lo justifiquen. Vue Router admite lazy loading; no exigir reorganización masiva por defecto.
- Conservar `createWebHashHistory()` salvo que exista requisito de URL y configuración de servidor que justifique cambiar a HTML5 history.

## 6. Formularios, accesibilidad y experiencia

- Usar etiquetas asociadas a inputs, estados de foco, navegación por teclado, mensajes de error legibles y `aria-*` donde proceda; no confiar solo en color.
- Validar al nivel de interfaz para ayudar al usuario; las reglas de negocio definitivas se validan nuevamente en Spring Boot.
- Indicar acciones en curso con estado `busy` o equivalente y evitar envíos dobles; conservar datos del usuario ante errores recuperables cuando sea seguro.
- No deshabilitar controles de seguridad en nombre de la accesibilidad ni mostrar mensajes de servidor que incluyan secretos o trazas.

## 7. Estilos y rendimiento

- Mantener las convenciones actuales de Tailwind 4 y `style.css`/`polish.css`; evitar reglas globales innecesarias o sobrescrituras masivas.
- Antes de agregar bibliotecas, evaluar tamaño, mantenimiento, compatibilidad y posibilidad de reutilizar dependencias presentes.
- Para listas grandes y problemas de rendimiento, medir primero; considerar paginación, virtualización o code splitting solo con evidencia. No afirmar mejoras de rendimiento sin mediciones.

## 8. Validación por tipo de cambio

| Cambio | Verificaciones mínimas (si el entorno lo permite) |
| --- | --- |
| `.vue` / `.ts` | `npm --prefix frontend run build`, revisar errores TypeScript y diff |
| Formularios y validación | Estados correctos/inválidos, mensajes de error, teclado y pruebas existentes `tests/` pertinentes |
| API y sesión | 200, 401, 403, expiración, CSRF, logout y protección real en Spring Boot si se altera el contrato |
| Rutas o roles | Navegación autorizada/no autorizada y backend por operación/objeto |
| Rendimiento | Medición reproducible antes/después; bundle/perfil pertinente |
| Documentación | Rutas, ejemplos, enlaces, consistencia con la implementación observada |

`npm --prefix frontend run build` no sustituye pruebas de comportamiento ni de seguridad. El `AGENTS.md` del profesor menciona `node --test tests/auth-frontend.mjs tests/customer-validation.mjs`: comprobar que esos archivos y su entorno existen antes de ejecutarlos. Vitest/Vue Test Utils son alternativas recomendadas por Vue, **no dependencias presentes ni instalación automática**.

## 9. Evolución iterativa de la guía

Actualizar una regla solo por: (a) nuevo requerimiento, (b) desviación observada y reproducible, (c) cambio real de versión/arquitectura o (d) práctica oficial más pertinente respaldada. Documentar en el cambio qué evidencia motivó la actualización y si exige migrar código (lo cual requiere autorización aparte). No convertir cada PR en edición obligatoria de AGENTS, orquestador y skills.

## 10. Fuentes oficiales (consultadas el 2026-10-27)

- Vue, `<script setup>`: https://vuejs.org/api/sfc-script-setup.html
- Vue, TypeScript y Composition API: https://vuejs.org/guide/typescript/composition-api.html
- Vue, guía de estilo: https://vuejs.org/style-guide/
- Vue, reglas esenciales: https://vuejs.org/style-guide/rules-essential.html
- Vue Router, lazy loading: https://router.vuejs.org/guide/advanced/lazy-loading.html
- Vue, rendimiento: https://vuejs.org/guide/best-practices/performance.html
- Vue, pruebas: https://vuejs.org/guide/scaling-up/testing.html
- Vue Test Utils: https://test-utils.vuejs.org/guide/
