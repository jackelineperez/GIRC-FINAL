# Documento Maestro — Parcial 2

**GIRC · Gestión Integral de Recursos y Comercialización**

| Dato | Equipo |
|---|---|
| Asignatura | Ingeniería de Software II |
| Docente | Yan Angarita Sanguino |
| Integrantes | Jackeline Pérez Parada y Juana Lizett González |
| Institución | Tecnológico de Antioquia (TdeA) – Institución Universitaria |
| Fecha de revisión | 22 de noviembre de 2026 |

Los datos de portada se tomaron de los Talleres 3 y 12. El material de curso consolidado incluye el enunciado aportado por el equipo. [Enunciado del Parcial 2](../../talleres/Parcial-2-Enunciado.md), [repositorio de GIRC en GitHub](https://github.com/jackelineperez/GIRC-FINAL).

## 1. Alcance de la entrega

GIRC permite consultar existencias y registrar pedidos comerciales. El operador selecciona productos y cantidades en React. Spring Boot valida la solicitud, rechaza claves repetidas, bloquea filas de producto para evaluar el stock, calcula los importes, persiste el pedido y publica un evento de aplicación.

El paquete raíz `com.girc` agrupa el catálogo de productos y la creación de pedidos. [Controladores](../../backend/src/main/java/com/girc/controller).

### Contrato HTTP implementado

| Método y ruta | Entrada y resultado |
|---|---|
| GET /api/v1/auth/csrf | Entrega el nombre de cabecera y token CSRF asociado a la sesión. |
| POST /api/v1/auth/registro | 201 con cuenta `USUARIO`. La asignación del rol pertenece al servidor. |
| POST /api/v1/auth/login | Verifica la contraseña BCrypt, rota el identificador de sesión y devuelve el perfil. |
| GET /api/v1/auth/sesion · POST /api/v1/auth/logout | Consulta del perfil autenticado y cierre de sesión con respuesta 204. |
| GET /api/v1/productos · POST /api/v1/productos | Catálogo autenticado. Alta exclusiva de `ADMINISTRADOR`. |
| GET /api/v1/pedidos | Usuario normal: pedidos propios. Administración: listado de todos los pedidos. |
| POST /api/v1/pedidos | Recibe `claveIdempotencia` e `items [{idProducto, cantidadSolicitada}]`. El propietario se toma de la sesión. Devuelve 201 con `PedidoResumenResponse` al completar la transacción. |

| HTTP | Cuándo se produce | Evidencia |
|---|---|---|
| 400 | JSON ilegible o falla de validación del DTO. MVC corta el flujo antes del servicio. | `PedidoControllerTest`, `GlobalExceptionHandler` |
| 401 / 403 | Sesión faltante, credenciales inválidas, permiso insuficiente o token CSRF inválido. | `GircIntegrationTest`, `SecurityConfig` |
| 404 | El producto consultado no existe. | `PedidoServiceTest`, `PedidoControllerTest` |
| 409 | La clave ya existe o la restricción de unicidad rechaza el guardado concurrente. | `PedidoServiceTest`, `PedidoControllerTest`, `GircIntegrationTest` |
| 422 | Un ítem supera las existencias restantes de su producto. | `PedidoServiceTest`, `PedidoControllerTest` |
| 201 | Servicio y commit exitosos. El código de orden usa prefijo `ORD-` y UUID. | `PedidoControllerTest` con servicio simulado |

La API responde con `ErrorResponse(timestamp, status, error, message, path)`. React mantiene el UUID durante los reintentos del mismo carrito abierto y lo renueva cuando cambia el contenido o termina con éxito. El backend comprueba la clave antes y después de los bloqueos, y convierte una colisión de unicidad en 409. [Componente de pedidos](../../frontend/src/components/PedidosSection.tsx), [cliente HTTP](../../frontend/src/services/gircApi.ts), [seguridad](../../backend/src/main/java/com/girc/config/SecurityConfig.java).

### Contraste con las referencias del curso

| Referencia | Resultado del contraste |
|---|---|
| Talleres 1 y 2, dominio y reglas | El caso comercial de consultar existencias y registrar pedidos tiene implementación. Las reglas de gestión, despacho y auditoría requieren código adicional. |
| Taller 3, RNF | Se conserva cada ID y se indica si tiene mecanismo o medición en la matriz del anexo. El CHECK de stock de la propuesta requiere verificación física. |
| Taller 9 y Actividad 10, UI y mapeo REST | React conecta acceso, inventario y pedidos a la API. El panel calcula indicadores y el reporte filtra y exporta CSV en el cliente. GitHub Pages publica la maqueta estática `site/`. |
| Taller 11, contrato OpenAPI | El documento incluye JWT y rutas aún pendientes. Esta sección registra las rutas operativas y los cuatro errores del pedido. |
| Taller 12, C4 y arquitectura | Las vistas actualizadas usan React, Nginx, Spring Boot y MariaDB. |
| db.pdf | El modelo JPA contiene usuarios, productos, pedidos y detalles. El propietario se guarda como identificador escalar en el pedido. |
| Captura Mermaid de talleres | El flujo previo propone JWT, notificación SMTP y 409 cuando se agota el stock. El flujo actual devuelve 409 por clave existente y 422 por stock insuficiente, crea en estado Pendiente y publica un evento en memoria. |

La correspondencia con el contrato del Taller 11 es parcial.

| Historia y operación propuesta | Estado en el repositorio |
|---|---|
| HU-01 · POST /api/v1/auth/login | Implementación con sesión HTTP y autorización por rol. El bloqueo 429 queda pendiente. |
| HU-02 · GET /api/v1/admin/kpis | La SPA calcula indicadores a partir de datos de la API. La ruta dedicada queda pendiente. |
| HU-03 · POST /api/v1/productos | Implementada para administración. El SKU es único. |
| Consulta de existencias · GET /api/v1/productos | Implementada. El Taller 11 la etiqueta HU-04 y la Actividad 10 la asocia a HU-03. |
| HU-04 · POST /api/v1/pedidos | Implementada con identidad y permisos de sesión. |
| HU-05 · GET /api/v1/reportes/ventas y /exportar | React filtra pedidos por fecha y exporta CSV. La API dedicada de reportes y la auditoría persistida quedan pendientes. |

Las reglas del Taller 2 tienen su propia numeración. El taller registra creación de pedido como HU-02 y el contrato del Taller 11 usa HU-04 para esa operación.

| Reglas de negocio del Taller 2 | Contraste con GIRC |
|---|---|
| RN-01.1 y RN-01.2 · SKU único y mínimo de stock positivo | `Producto` declara unicidad del SKU y `@Min(1)` para `stockMinimo`. El alta comercial exige el rol de administración. |
| RN-02.1 y RN-02.2 · Rechazo por falta de stock y descuento al confirmar | `PedidoServiceImpl` comprueba y descuenta existencias en la transacción. El estado inicial es `Pendiente`. |
| RN-03.1 y RN-03.2 · Motivo y saldo de ajustes manuales | El flujo de ajustes manuales queda pendiente. La validación de saldo del pedido pertenece a RN-02.1. |
| RN-04.1 y RN-04.2 · Umbral y agotamiento | El pedido cambia el producto a `Crítico` si queda stock hasta el mínimo y a `Agotado` si llega a cero. La alerta por canal externo queda pendiente. |
| RN-05.1 y RN-05.2 · Rango de fechas y estados para reportes | React filtra por rango y exporta CSV. La validación de rangos y la selección obligatoria de estados del reporte quedan pendientes. |

[Entidad Producto](../../backend/src/main/java/com/girc/domain/entity/Producto.java), [servicio de pedidos](../../backend/src/main/java/com/girc/service/PedidoServiceImpl.java).

## 2. Estilo arquitectónico y atributos de calidad

El backend es un **monolito modular en capas**, con un solo proceso Spring Boot y separación lógica por `controller`, `service`, `repository`, `domain.entity`, `dto` y `exception`. React se despliega aparte con Nginx. Una transacción local coordina las escrituras de stock, pedido y detalles.

Los microservicios repartirían despliegues y agregarían coordinación para sostener la integridad de stock. Una arquitectura hexagonal explícita aportaría puertos de dominio independientes de Spring Data y exigiría introducir adaptadores. En el alcance actual las capas permiten probar el servicio con dobles y desplegar una sola API. El catálogo usa `ProductoService` para acceder al repositorio. [ADR de estilo](adr/ADR-001-monolito-modular-en-capas.md).

La integridad se apoya en transacciones, bloqueo y unicidad. La mantenibilidad se apoya en el DTO de entrada y las responsabilidades del flujo de pedido. Los objetivos de latencia, concurrencia y usabilidad de los talleres siguen pendientes de medición. [Trazabilidad RNF](Trazabilidad-RNF.md).

## 3. Modelo C4

| Vista | Lectura |
|---|---|
| Contexto | El operador comercial consulta existencias y registra pedidos. El límite representa GIRC como sistema completo. |
| Contenedores | React/TypeScript en el navegador, Nginx como servidor y proxy, API Java 21/Spring Boot 3.4.3 y MariaDB mediante JDBC. |
| Componentes de la API | Spring Security gestiona acceso y CSRF. Spring MVC valida los DTO, los servicios ejecutan los casos de uso y el advice convierte excepciones de negocio. |

[Vista de diagramas y fuentes Mermaid](diagramas.md).

## 4. UML

- **Clases.** `Pedido` compone 0..* detalles en el modelo de persistencia. Cada detalle pertenece a un pedido y referencia un producto. El modelo incluye las enumeraciones de estado `EstadoProducto` (`DISPONIBLE`, `CRITICO`, `AGOTADO`) y `EstadoPedido` (`PENDIENTE`, `CONFIRMADO`, `CANCELADO`). El DTO exige 1..* ítems. El identificador del usuario es escalar. Las operaciones de stock están en el servicio. [Fuente](diagrams/uml-clases-dominio.mmd).
- **Secuencia.** La API valida sesión, CSRF y DTO. El servicio bloquea IDs distintos en orden ascendente y comprueba el stock acumulado de productos repetidos. Los rechazos devuelven 400, 401, 403, 404, 409 o 422. Ante éxito publica `PedidoCreadoEvent` en memoria antes del commit y responde 201 después del commit. [Fuente](diagrams/uml-secuencia-crear-pedido.mmd).
- **Despliegue.** Compose enlaza Nginx (80), API (8080) y MariaDB (3307 de host por defecto, 3306 interno) a loopback. El volumen `mariadb_data` persiste la base y su healthcheck condiciona el arranque de la API. Vite usa 5173 y su propio proxy. El diagrama distingue la topología HTTPS propuesta para producción. [Fuente](diagrams/uml-despliegue.mmd), [Compose](../../docker-compose.yml), [Vite](../../frontend/vite.config.ts).

## 5. Diseño de datos y persistencia

`usuarios`, `productos`, `pedidos` y `detalles_pedido` forman el esquema de GIRC. El modelo declara PK identity, correo/SKU/código de orden/clave únicos, FK obligatorias e índices. Los importes usan `BigDecimal` de precisión 12,2. Las relaciones de detalle son `FetchType.LAZY`. Los estados y roles usan `@Enumerated(EnumType.STRING)`. El arranque crea el esquema y carga un catálogo de demostración. El administrador de desarrollo requiere perfil `dev` y contraseña suministrada por entorno. [Diccionario de datos y ORM](persistencia/diccionario-datos.md).

## 6. Código limpio, SOLID y patrones

El caso de pedido separa HTTP, reglas, acceso a datos y errores. `@RequiredArgsConstructor` inyecta contratos y el DIP es parcial porque el servicio usa tipos de Spring. El DTO aísla el contrato de entrada. Los repositorios abstraen CRUD y consultas. `@Transactional` delimita la unidad de trabajo. El publisher emite el evento en memoria antes del commit. El evento carece de consumidor. [Fragmentos comentados](Evidencia-SOLID-y-patrones.md).

## 7. Decisiones arquitectónicas

1. [ADR-001 · Monolito modular en capas](adr/ADR-001-monolito-modular-en-capas.md), aceptada.
2. [ADR-002 · Transacciones y bloqueo pesimista](adr/ADR-002-transacciones-y-bloqueo-pesimista.md), aceptada.
3. [ADR-003 · MariaDB y JPA](adr/ADR-003-mariadb-y-jpa.md), aceptada.
4. [ADR-004 · Sesión y autorización](adr/ADR-004-seguridad-y-autenticacion.md), aceptada.

## 8. Pruebas automatizadas y contraste con la Unidad 3

La guía de la Unidad 3 fija un mínimo de **3 pruebas unitarias del servicio principal y 1 prueba MockMvc de su controlador**. La línea base de 27 pruebas se amplió con regresiones de validación, concurrencia y seguridad. [Enunciado del examen](../../talleres/Parcial-2-Enunciado.md), [guía de la Unidad 3](../../talleres/Unidad-3-Guia-de-Pruebas-Automatizadas.md).

### Ejecución en verde

El 22 de noviembre de 2026, `mvn clean test` terminó con **BUILD SUCCESS, 32 pruebas, 0 fallos, 0 errores y 0 omitidas**. En otra ejecución, las 2 pruebas de `GircIntegrationTest` pasaron con MariaDB 12.2 en una instancia aislada. Los informes de Surefire quedan en `backend/target/surefire-reports/`.

```powershell
mvn -f backend/pom.xml clean test
```

El frontend compiló con `npm run build`, que valida TypeScript y ejecuta el empaquetado de Vite. [Flujo de CI](../../.github/workflows/ci.yml).

### Cobertura por criterio

| Criterio de la guía | Evidencia de GIRC |
|---|---|
| Servicio · JUnit 5 y Mockito | `AuthServiceTest` verifica registro y credenciales. `PedidoServiceTest` verifica cálculo, stock, orden de bloqueos, evento y colisión. |
| API · `@WebMvcTest` y MockMvc | `AuthControllerTest`, `ProductoControllerTest` y `PedidoControllerTest` verifican contratos HTTP con colaboradores simulados. |
| Persistencia · `@DataJpaTest` y H2 | `InventarioYPedidosDataJpaTest` (3). Comprueba el modo de bloqueo, persistencia de detalle en cascada, consulta de idempotencia y violación de unicidad. |
| Integración · `@SpringBootTest` | `GircIntegrationTest` inicia el contexto con H2 o MariaDB. Verifica CSRF, sesión, roles, separación de pedidos y concurrencia con clave repetida. |

### Correspondencia con los escenarios de la guía

| Escenario | Evidencia del backend activo |
|---|---|
| Camino feliz y estado inicial | El servicio calcula el total, descuenta el stock y asigna `Pendiente`. MockMvc comprueba el HTTP 201. |
| Disponibilidad y conflictos | Stock insuficiente se traduce a 422 y clave de idempotencia existente a 409. |
| Recurso inexistente o inactivo | GIRC comprueba la excepción por producto ausente en el servicio. El catálogo carece de un campo de activación del producto. |
| Eventos | GIRC verifica una publicación de `PedidoCreadoEvent` en el camino feliz y ninguna en cada rechazo probado. La comprobación observa el publicador simulado. |
| Entrada 400 y formato de errores | MockMvc comprueba cantidad cero, campos obligatorios ausentes o inválidos y lista vacía, sin llamadas al servicio. Los casos 409 y 422 verifican el código HTTP y campos de `ErrorResponse`. |
| Consultas y restricciones | H2 verifica el modo `PESSIMISTIC_WRITE` de la consulta JPQL y el comportamiento de persistencia e idempotencia. |

### Ejemplo AAA en GIRC

En `PedidoServiceTest.crearPedido_CaminoFeliz_CalculaTotalYDescuentaStock`, **Arrange** prepara stock de 10 y una compra de 4 unidades. **Act** invoca el servicio con la identidad autenticada. **Assert** comprueba total 50,00, stock de 6, estado `Crítico`, una llamada a `saveAndFlush` y una publicación de `PedidoCreadoEvent`. [Servicio](../../backend/src/test/java/com/girc/service/PedidoServiceTest.java), [integración](../../backend/src/test/java/com/girc/GircIntegrationTest.java).

### Brechas de cobertura

- **Operación.** Falta validar el despliegue Docker completo en un entorno con Docker y medir los escenarios de carga definidos por los RNF.
- **Concurrencia.** La integración cubre dos peticiones con la misma clave y el mismo producto. Quedan pendientes escenarios de carga con pedidos multítem y reintentos de red.

## 9. Brechas antes de producción

| Área | Trabajo pendiente |
|---|---|
| Identidad | TLS para producción, revocación centralizada de sesiones y control de tasa de intentos de login. |
| Integridad | Pruebas de carga sobre MariaDB y observabilidad de tiempos de espera por bloqueos. |
| API y datos | Migraciones versionadas y paginación de catálogo y pedidos. |
| Eventos | Adoptar consumo después de commit y entrega durable si el caso lo exige. El proyecto carece de SMTP real y de integración de pagos. |
| Operación | Secretos externos, restauración de backups, métricas y pruebas de carga. |

La entrega consta del PDF o el Word consolidado y del repositorio con las fuentes de los diagramas y los ADRs en `docs/hito-2`. [Repositorio de la entrega](https://github.com/jackelineperez/GIRC-FINAL).

| Requisito del examen | Dónde se acredita |
|---|---|
| Estilo y RNF, tres vistas C4 | Secciones 2–3 y anexos de diagramas y trazabilidad RNF |
| Tres vistas UML, incluidos errores y producción | Sección 4 y anexo de diagramas. Producción se presenta como propuesta. |
| Diccionario y ORM/JPA | Sección 5 y anexo de datos |
| Código limpio, patrones y mínimo tres ADRs | Secciones 6–7 y anexos de código y decisiones. Hay cuatro ADRs aceptados. |
| Documento consolidado y repositorio | PDF o Word consolidado, fuentes Mermaid y ADRs en `docs/hito-2`, y código Spring Boot en `backend` |
