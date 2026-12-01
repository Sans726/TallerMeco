# Pruebas funcionales con datos ficticios

Instancia de referencia creada el 3 de noviembre de 2026. Solo es accesible desde el equipo local y vive mientras siga en ejecución el proceso de preparación. La información de esta ejecución es histórica: confirma que siga activa o usa los valores mostrados por una nueva ejecución.

- **Interfaz:** http://127.0.0.1:37179/#/login
- **Credenciales temporales:** archivo `/tmp/tallermeco-fixtures-sw89ghm5/credenciales.txt`. Consultarlo localmente con `cat /tmp/tallermeco-fixtures-sw89ghm5/credenciales.txt`. Todas las cuentas son ficticias y comparten una contraseña aleatoria de esta instancia; no la reutilices fuera de ella.
- **Registro de integración:** `/tmp/tallermeco-fixtures-sw89ghm5/maven-integration.log`.
- **Proceso responsable:** PID `64539`, `python3 scripts/fixtures-isolated.py`.
- **Base temporal:** MariaDB 12.3.2 en el contenedor nuevo `tallermeco-fixtures-e7b642adc147`, servidor local `127.0.0.1:42325`, datos en tmpfs. La interfaz usa el esquema `tallermeco_fixtures`. La suite usa `tallermeco_it` y `tallermeco_mig` separados.

La URL y el PID cambian al volver a ejecutar el preparador. Esta dirección no usa el puerto 8080: ese puerto pertenece al proxy de otro proyecto. Si la instancia se detiene o se reinicia el equipo, hay que crear otra y usar los valores nuevos.

## Seguridad y aislamiento

El script no lee `.env`, no inicia `tallermeco-db`, no utiliza el volumen `.local/mariadb` ni conecta con el esquema `tallermeco` existente. Compila copias del backend y frontend en un directorio temporal nuevo, crea un contenedor MariaDB con nombre y etiqueta aleatorios, `--pull=never`, sin bind mounts ni volúmenes persistentes y con `/var/lib/mysql` en tmpfs. **Antes de cargar los datos**, comprueba identidad, etiqueta, montaje y publicación local de ese contenedor. Cada ejecución crea una base vacía y contraseñas nuevas.

El directorio temporal tiene permisos `700` y el archivo de credenciales `600`. Los datos de demostración son ficticios y solo sirven para la instancia local. Los resultados HTTP se validaron contra la instancia nueva; no se automatizó una sesión visual de navegador porque el entorno de automatización no ofrecía un navegador.

## Usuarios

| Rol | Alcance de la prueba |
| --- | --- |
| ADMIN | Los tres talleres |
| RECEPTIONIST | Solo Taller Alfa |
| MECHANIC | Vehículo de la orden asignada |
| CLIENT de Cliente Alfa | Vehículos propios; talleres Alfa y Beta |
| CLIENT adicionales | Vehículos propios de cada cliente |

La contraseña temporal se consulta en el archivo indicado; no está incorporada a este documento ni al repositorio. Cierra sesión antes de probar otro rol.

## Datos preparados

La relación de un vehículo con un taller se deriva de la asociación activa entre su cliente y el taller. Cliente Alfa está vinculado a **Alfa y Beta**. Las órdenes no guardan directamente un taller; no se inventó esa relación. Las placas pueden repetirse; los VIN son únicos.

| Cliente | Talleres vinculados | VIN | Placa |
| --- | --- | --- | --- |
| Cliente Alfa | Alfa y Beta | `1HGCM82633A000001` | `DUP-123` |
| Cliente Alfa | Alfa y Beta | `1HGCM82633A000002` | `TST-002` |
| Cliente Alfa | Alfa y Beta | `1HGCM82633A000003` | `TST-003` |
| Cliente Beta | Alfa | `1HGCM82633A000004` | `TST-004` |
| Cliente Beta | Alfa | `1HGCM82633A000005` | `TST-005` |
| Cliente Gamma | Beta | `1HGCM82633A000006` | `DUP-123` |
| Cliente Gamma | Beta | `1HGCM82633A000007` | `TST-007` |
| Cliente Gamma | Beta | `1HGCM82633A000008` | `TST-008` |
| Cliente Delta | Gamma | `1HGCM82633A000009` | `TST-009` |
| Cliente Delta | Gamma | `1HGCM82633A000010` | `TST-010` |
| Cliente Epsilon | Alfa | `1HGCM82633A000011` | `TST-011` |
| Cliente Epsilon | Alfa | `1HGCM82633A000012` | `TST-012` |

Hay una orden para el vehículo `...000001` asignada a Mecanico Prueba y una orden para `...000006` sin asignar. Los dos vehículos con `DUP-123` aparecen juntos en el taller Beta porque el propietario del primero está vinculado a Beta.

## Recorrido desde el navegador

1. Abre la URL de la instancia y accede con el usuario y la contraseña del archivo temporal.
2. En cada cambio de cuenta, usa **Cerrar sesión** antes de entrar con otro usuario.
3. Las búsquedas aceptan fragmentos; espera a que termine el indicador de carga antes de comprobar el resultado.

### Administración

1. Entra como ADMIN y abre **Vehículos**.
2. Selecciona **Taller Alfa**. Busca `1HGCM82633A000001`: aparece un vehículo de Cliente Alfa. Abre **Ver ficha** y confirma VIN, placa `DUP-123`, propietario y taller vinculado Alfa.
3. Busca `1hgcm82633a000001`: debe aparecer el mismo resultado.
4. Selecciona **Taller Beta** y busca `DUP-123`: deben aparecer dos vehículos, de Cliente Alfa y Cliente Gamma, con VIN terminados en `000001` y `000006`.
5. Selecciona **Taller Gamma** y busca `1HGCM82633A000001`: no debe aparecer ningún vehículo. Busca `NO-EXISTE`: también debe quedar vacío.
6. En Alfa y Beta busca `1HGCM82633A000001`: ambos resultados reflejan la vinculación del mismo cliente a ambos talleres; no son dos vehículos diferentes.

### Recepción

1. Entra como RECEPTIONIST y abre **Vehículos**.
2. Solo debe poder seleccionar **Taller Alfa**. Busca `DUP-123`: aparece el vehículo de Cliente Alfa, no el de Cliente Gamma.
3. Busca `1HGCM82633A000006`: no debe aparecer. La API tampoco debe permitir consultar el directorio de Beta cambiando el identificador de taller.

### Cliente

1. Entra con el usuario CLIENT de Cliente Alfa y abre **Mis vehículos**.
2. Comprueba que se muestran Alfa y Beta como talleres vinculados a la cuenta y que hay tres vehículos propios.
3. Busca `tst-002` y luego `1hgcm82633a000002`: aparece el vehículo terminado en `000002`.
4. Busca `1HGCM82633A000006` o `NO-EXISTE`: no deben aparecer resultados.

### Mecánico

1. Entra como `mecanico@example.invalid` y abre **Vehículos asignados**.
2. Busca `1HGCM82633A000001` o `DUP-123`: aparece el vehículo asignado de Cliente Alfa.
3. Busca `1HGCM82633A000006`: no debe aparecer porque su orden no está asignada a este mecánico.
4. El modelo actual no permite atribuir con certeza un taller concreto a la orden; la vista del mecánico no muestra uno inventado.

## Registro de validaciones

El estado se refiere a la evidencia indicada, no a una certificación completa del proyecto.

| Prueba | Tipo y origen | Estado |
| --- | --- | --- |
| TEST 01: buscar `DUP-123` en Taller Beta | Manual, resultado comunicado por el usuario | **Aprobada:** se mostraron los dos vehículos esperados con sus datos correctos. El usuario no indicó fecha ni rol; no se infieren. |
| TEST 02: buscar el mismo VIN en mayúsculas y minúsculas desde la interfaz | Manual | **Pendiente:** aún no existe confirmación manual, aunque sí hay comprobaciones automatizadas de búsqueda. |
| Búsqueda por rol, asociación multitaller y acceso no autorizado | Manual | **Pendiente:** los recorridos de recepción, cliente y mecánico anteriores no tienen confirmación manual aportada. |
| Búsqueda y permisos mediante HTTP | Automatizada, preparador de datos ficticios, ejecución anterior del 3 de noviembre de 2026 | Aprobada para VIN en minúsculas, placa repetida y ausente, taller, cliente propio/ajeno, mecánico asignado/no asignado y acceso anónimo 401. No equivale a prueba visual. |
| Suite Maven en MariaDB aislada | Automatizada, ejecución anterior de Codex del 3 de noviembre de 2026; registro temporal indicado arriba | **41 pruebas aprobadas**, 0 fallos, 0 errores y 0 omitidas. Incluye `StatusVehicleIntegrationTest` y `MigrationCompatibilityTest`; no se volvió a ejecutar para esta actualización documental. |
| Compilación y disponibilidad HTTP | Automatizada, ejecución anterior en la copia aislada | Vite y Maven compilaron; la raíz respondió 200 con HTML. La automatización de navegador no estaba disponible. |
| V1–V7 y compatibilidad de motor | Automatizada, ejecución anterior en base desechable | Flyway aplicó/validó las migraciones; advirtió que MariaDB 12.3 es posterior a su rango probado. Esto no certifica compatibilidad general. |

Las pruebas manuales pendientes incluyen, además de TEST 02, la confirmación de los recorridos por rol, placa inexistente y aislamiento en la interfaz. Los resultados automatizados no demuestran que esos recorridos se hayan comprobado visualmente.

## Repetir o detener la instancia

Desde la raíz del repositorio, con Java, Node, dependencias frontend, Maven local, Podman y la imagen MariaDB 12.3.2 ya disponibles:

```sh
python3 scripts/fixtures-isolated.py
```

El preparador muestra la URL, ruta de credenciales, resultado de integración y PID nuevos. Mantén el proceso abierto mientras uses la interfaz. Cada ejecución crea una instancia nueva; no inserta en instancias anteriores. Requiere permiso para ejecutar Podman y escuchar en puertos locales.

Para terminar **esta** ejecución, primero comprueba que el PID sigue siendo el preparador y después envíale SIGINT:

```sh
ps -p 64539 -o pid=,args=
kill -INT 64539
```

Ejecuta el segundo comando solo si el primero muestra `python3 scripts/fixtures-isolated.py`. El preparador detiene su aplicación y comprueba nombre y etiqueta antes de detener su propio contenedor; `--rm` elimina el contenedor y los datos en tmpfs desaparecen. No elimina otros contenedores ni bases. El directorio temporal de compilación, logs y credenciales permanece para inspección; tras dejar de necesitar las credenciales de esta ejecución puedes eliminar **solo ese archivo**:

```sh
rm -- /tmp/tallermeco-fixtures-sw89ghm5/credenciales.txt
```

Si el preparador terminara inesperadamente y quedara su contenedor activo, confirma primero que la etiqueta de este contenedor sea exactamente `e7b642adc147`; solo entonces puedes detener ese contenedor de prueba:

```sh
podman inspect --format '{{ index .Config.Labels "mx.tallermeco.disposable-fixtures" }}' tallermeco-fixtures-e7b642adc147
podman stop tallermeco-fixtures-e7b642adc147
```

No reutilices el PID ni la ruta de esta guía para otra ejecución sin leer los valores que muestre el nuevo proceso.
