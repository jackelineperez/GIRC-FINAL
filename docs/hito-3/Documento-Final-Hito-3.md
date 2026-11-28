::: {.cover-page}

Examen final · Proyecto integrador · Hito 3

# GIRC — Gestión Integral de Recursos y Comercialización {.cover-title}

**Consolidación de arquitectura, calidad de software, DevOps e ingeniería asistida por IA**

| Dato | Equipo |
|---|---|
| Integrantes | Jackeline Pérez Parada y Juana Lizett González |
| Docente | Yan Angarita Sanguino |
| Asignatura | Ingeniería de Software II |
| Institución | Tecnológico de Antioquia (TdeA) · Institución Universitaria |
| Repositorio público | [https://github.com/jackelineperez/GIRC-FINAL](https://github.com/jackelineperez/GIRC-FINAL) |
| Motor de base de datos | MariaDB |

:::

## 1. Trazabilidad de los tres hitos

GIRC permite consultar inventario y registrar un pedido sin descontar dos veces el stock cuando se repite la clave de idempotencia. React y TypeScript componen la interfaz, Spring Boot aplica validaciones y permisos, y MariaDB persiste las cuentas, productos, pedidos y detalles. Vite actúa como proxy en desarrollo. Compose configura Nginx para servir la SPA y reenviar la API. GitHub Pages publica la maqueta estática de `site/`.

MariaDB es el motor operativo elegido por el equipo. Mantiene el mismo dialecto entre la semilla SQL, el driver JDBC y el despliegue. La evidencia local usa MariaDB **12.2.2** en una instancia aislada. Compose usa la imagen **11.4**, con volumen persistente y acceso para DBeaver por el puerto local configurado. [Decisión de persistencia](../hito-2/adr/ADR-003-mariadb-y-jpa.md).

- **Hito 1.** Los escenarios Gherkin formulan los criterios de aceptación y OpenAPI especifica las operaciones de sesión, catálogo y pedidos. [Gherkin](../hito-1/escenarios-girc.feature), [OpenAPI](../hito-1/openapi.yaml).
- **Hito 2.** Las vistas C4 y UML muestran los límites del sistema, sus componentes, sus datos y el flujo de pedido. Los ADR justifican las capas, el bloqueo, la elección de MariaDB y los permisos de sesión. [Índice Hito 2](../hito-2/README.md), [requisitos no funcionales](../hito-2/Trazabilidad-RNF.md).
- **Hito 3.** La suite verifica reglas y contratos. Los Dockerfiles de varias etapas separan compilación y ejecución. GitHub Actions ejecuta las pruebas y compila la SPA. La auditoría revisa los cinco temas de seguridad solicitados en la guía.

| Regla | Criterio observable | Prueba |
|---|---|---|
| RN-01.1 y RN-01.2 | SKU único y stock mínimo positivo. | `ProductoControllerTest`: SKU repetido y datos inválidos. |
| RN-02.1 | La cantidad mayor a las existencias se rechaza con 422 y se conserva el stock. | `PedidoServiceTest` y `PedidoControllerTest`: stock insuficiente. |
| RN-02.2 | Un pedido exitoso calcula el total, descuenta existencias, guarda la cabecera y devuelve 201. | `PedidoServiceTest`, `PedidoControllerTest` y `GircIntegrationTest`. |
| RN-04.1 | El producto con stock positivo igual o inferior al umbral pasa a Crítico. | `PedidoServiceTest`: el camino feliz deja seis unidades con mínimo seis. |
| RNF-04 del Taller 12 | La misma clave de pedido produce una sola compra y un conflicto 409. | `GircIntegrationTest`: dos solicitudes con la misma clave y un solo descuento. |
| RNF-03 | Solo administración puede crear productos y cada operador consulta sus propios pedidos. | `GircIntegrationTest`: control de sesión, CSRF, roles y propietario. |

## 2. Evidencias de ejecución

### Evidencia 1 · Pruebas automatizadas

La ejecución local de `mvn clean package` incluyó la fase `test` y empaquetó la API. Pasaron **32 pruebas**, con **0 fallos, 0 errores y 0 omitidas**. La compilación local del frontend con `npm run build` también terminó correctamente. [Salida de consola](evidencias/maven.txt).

```text
[INFO] Tests run: 32, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### Evidencia 2 · Docker Compose

Este equipo carece del motor Docker, por lo que GitHub Actions ejecuta la comprobación en un runner Linux mediante `compose-smoke`. El job construye las imágenes, espera los healthchecks de MariaDB, API y frontend, ejecuta `docker compose ps` y comprueba el acceso a la API por Nginx.

> **Espacio para captura · Docker Compose.** En el job [Docker Compose - Arranque con MariaDB](https://github.com/jackelineperez/GIRC-FINAL/actions/runs/46089504509/job/140806996485), abre el paso **Construir y verificar la pila**. Inserta una captura de la salida real de `docker compose ps` donde se vean `girc-db`, `girc-backend` y `girc-frontend` con estado saludable.

### Evidencia 3 · Pedido y persistencia en MariaDB

Se registró una operadora de prueba (201), inició sesión (200) y se consultó el catálogo mediante el proxy del frontend. Spring Boot respondió 201 al crear el pedido y el historial de la cuenta devolvió la misma orden. La tabla resume la respuesta HTTP y la consulta ejecutada en MariaDB. [Recorrido HTTP](evidencias/recorrido-api.txt), [consulta SQL](evidencias/persistencia-mariadb.txt).

| Dato | Resultado observado |
|---|---|
| Código de orden | `ORD-D50EB086-202B-4204-BAFE-37D1A00DE9E2` |
| Estado | Pendiente en la API y `PENDIENTE` en MariaDB |
| Producto y cantidad | `GIRC-TEC-001`, 1 unidad |
| Subtotal y total | 89.900,00 |
| Stock | 24 antes del pedido y 23 después, confirmado por la API y MariaDB |

> **Espacio para captura · Navegador.** Inserta la pantalla de confirmación de un pedido de prueba en la aplicación React, con código de orden, total y estado. Usa el mismo código en la captura de DBeaver.

> **Espacio para captura · DBeaver.** En la conexión MariaDB, ejecuta una consulta que relacione `pedidos`, `detalles_pedido` y `productos`. Inserta el resultado con el mismo código de orden, SKU, cantidad y stock resultante. Mantén las credenciales fuera de la imagen.

### Evidencia 4 · GitHub Actions

La [ejecución verificada de GIRC CI](https://github.com/jackelineperez/GIRC-FINAL/actions/runs/46089504509), asociada al commit `b6f40ee`, terminó en verde en los tres trabajos. El backend pasó `mvn clean test`, el frontend completó la compilación y `compose-smoke` verificó el arranque de los tres servicios con MariaDB 11.4, la salud de la API y su acceso a través de Nginx.

> **Espacio para captura · GitHub Actions.** Abre el resumen de la ejecución de **GIRC CI** del Hito 3. Inserta una captura donde se vean el commit y los tres trabajos con marca verde. Usa la ejecución que incluye el trabajo de Docker Compose.

## 3. Bitácora de auditoría defensiva con IA

### Prompt utilizado

> Revisa de manera defensiva el flujo de pedidos de GIRC. Contrasta los escenarios Gherkin, las reglas RN-02 y RNF-03 y el contrato OpenAPI con PedidoController, PedidoServiceImpl, sus repositorios, DTO y configuración. Registra hallazgos sobre autorización por objeto, exposición de secretos, consultas parametrizadas, validación y mensajes de error. Vincula cada conclusión a código o a una prueba. Distingue controles comprobados, mejoras e incógnitas. Conserva la sesión y la regla de stock como restricciones del diseño.

### Cinco aspectos de la guía

| Aspecto | Observación y evidencia |
|---|---|
| BOLA/IDOR | El controlador obtiene el dueño del pedido del principal autenticado. El servicio filtra por ID de ese usuario salvo que su rol sea ADMINISTRADOR. La integración comprueba que la cuenta solo vea sus pedidos y que la administración pueda verlos todos. |
| Exposición de secretos | `.env.example` contiene `DB_PASSWORD` vacío, Compose requiere el valor en el entorno y Git ignora `.env` y sus variantes. El frontend tenía una copia amplia del contexto Docker. Los nuevos `.dockerignore` excluyen configuraciones locales, llaves y artefactos antes de construir imágenes. |
| Inyección SQL o JPQL | En el flujo revisado, `findByIdWithLock` usa `:id` y `@Param("id")`, y `existsByClaveIdempotencia` es una consulta derivada de Spring Data. Los valores de entrada se pasan como parámetros. La conclusión se limita a estas consultas. |
| Validación de entradas | `@Valid` aplica las restricciones del DTO. La clave tiene máximo 100 caracteres y la lista exige ítems presentes, cantidades positivas y producto identificado. MockMvc comprueba el 400 para clave larga o ítem nulo. |
| Fuga de detalles internos | El controlador de errores responde con `ErrorResponse` y el mensaje de JSON inválido es genérico. La configuración ahora explicita que el manejador de respaldo de Spring no incluya traza, mensaje interno ni clase de excepción. |

[OWASP · Autorización por objeto](https://api-security.owasp.org/editions/2023/en/0xa1-broken-object-level-authorization/) · [OWASP · Consultas parametrizadas](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html) · [OWASP · Manejo de errores](https://cheatsheetseries.owasp.org/cheatsheets/Error_Handling_Cheat_Sheet.html)

### Antes y después

**Propiedad del pedido.** En la revisión previa a la sesión HTTP, el servicio tomaba del DTO la identidad que persistía en la cabecera.

```java
// Antes, dentro del constructor del pedido
.idUsuario(request.idUsuario())
```

La versión actual delega con la identidad del principal que Spring Security recupera de la sesión.

```java
// Después, en PedidoController
return ResponseEntity.status(HttpStatus.CREATED)
        .body(pedidoService.crearPedido(usuario.id(), request));
```

El listado para un usuario se restringe por su ID en el repositorio. Con ello, el backend decide quién puede operar sobre los pedidos. La prueba de integración verifica este límite con cuentas de prueba. [Controlador](../../backend/src/main/java/com/girc/controller/PedidoController.java), [servicio](../../backend/src/main/java/com/girc/service/PedidoServiceImpl.java), [prueba](../../backend/src/test/java/com/girc/GircIntegrationTest.java).

**Contexto Docker.** El frontend usa `COPY . .`. Antes, Git ignoraba los archivos locales pero el contexto Docker carecía de reglas propias. Ahora Docker excluye archivos antes de hacer la copia. Esto reduce el material que llega a la fase de construcción y evita incluir archivos de desarrollo que pudieran contener credenciales.

```text
# Extracto de frontend/.dockerignore
node_modules/
dist/
.env*
.npmrc
**/*.key
**/*.pem
```

[Dockerfile](../../frontend/Dockerfile), [exclusiones de frontend](../../frontend/.dockerignore), [exclusiones de backend](../../backend/.dockerignore).

## 4. Argumentación arquitectónica

### Cómo las especificaciones orientaron el trabajo con IA

Gherkin define resultados verificables, como el descuento de stock y el 422 cuando la cantidad supera las existencias. El contrato OpenAPI delimita las entradas, los estados HTTP y la sesión. El C4 y los ADR indican en qué capa corresponde cada responsabilidad. Al usar esas referencias en el prompt se puede revisar si una propuesta respeta la regla, el contrato y la arquitectura antes de aplicarla.

### Qué verifican Mockito y MockMvc

Mockito permite comprobar el cálculo, las reglas de stock y las llamadas al repositorio simulando los colaboradores. MockMvc recorre el controlador y los componentes web para comprobar el JSON, los códigos HTTP y los errores. `GircIntegrationTest` añade el contexto completo y la persistencia. Con MariaDB se pudo comprobar el comportamiento concurrente usando el motor real.

### Qué aportan las etapas de Docker, el healthcheck y CI

El Dockerfile compila el backend con Maven y JDK 21 y copia el JAR a una imagen JRE con usuario sin privilegios. El frontend se compila con Node y Nginx sirve el resultado. El healthcheck de MariaDB condiciona el inicio de la API y el frontend espera a que la API esté saludable. El volumen persiste los datos tras recrear el contenedor. GitHub Actions comprueba las pruebas y la compilación al integrar cambios en `main`. El nuevo trabajo Docker verifica la pila y deja su estado en el registro de CI.
