# GIRC

**Sistema de Gestión Integral de Recursos y Comercialización**

GIRC permite consultar el inventario, revisar niveles de stock y registrar pedidos de varios productos desde una consola web. El backend calcula el total neto, valida disponibilidad bajo bloqueo transaccional, descuenta existencias y publica un evento de pedido creado.

## Tecnologías

- Java 21 y Spring Boot 3.4
- Spring Security con sesión HTTP y CSRF
- Spring Data JPA y MariaDB
- React 18, TypeScript y Vite
- JUnit 5, Mockito, MockMvc y H2
- Docker Compose

## Funcionalidad actual

- `GET /api/v1/auth/csrf`: obtiene el token para enviar en las escrituras. `POST /api/v1/auth/registro` crea una cuenta `USUARIO`. `POST /api/v1/auth/login`, `GET /api/v1/auth/sesion` y `POST /api/v1/auth/logout` administran la sesión.
- `GET /api/v1/productos`: catálogo para usuarios autenticados. `POST /api/v1/productos`: alta exclusiva de `ADMINISTRADOR`.
- `GET /api/v1/pedidos`: pedidos propios o todos para `ADMINISTRADOR`. `POST /api/v1/pedidos`: registra un pedido a nombre de la cuenta autenticada.
- Reglas de inventario: no permite solicitar más unidades que las disponibles; actualiza el producto a `Disponible`, `Crítico` o `Agotado`.
- Idempotencia: rechaza una clave reutilizada con HTTP 409.
- Errores estandarizados en `ErrorResponse`: 400 para validaciones, 404 para producto ausente y 422 para stock insuficiente.
- La interfaz permite buscar por nombre/SKU, filtrar por estado, armar el pedido y ver su confirmación.

## Ejecutar localmente

### Backend

Para usar una instalación local de MariaDB, crea el esquema `GIRC` y un usuario con permisos sobre ese esquema. Desde DBeaver selecciona el driver **MariaDB**, host `127.0.0.1`, puerto `3306` y la base `GIRC`. Usa el mismo usuario en Spring Boot.

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:mariadb://127.0.0.1:3306/GIRC"
$env:SPRING_DATASOURCE_USERNAME = "girc"
$env:SPRING_DATASOURCE_PASSWORD = "<tu contraseña local>"
cd backend
mvn spring-boot:run
```

La aplicación publica su API en `http://localhost:8080`.

Para probar permisos de administración en un backend local, activa el perfil `dev` con `SPRING_PROFILES_ACTIVE=dev` y proporciona `GIRC_DEV_ADMIN_PASSWORD` mediante el entorno antes de arrancar. El perfil crea o actualiza `admin@girc.com` con una contraseña elegida por el equipo. Mantén el perfil `dev` desactivado fuera de desarrollo. Para un administrador fuera de desarrollo, un operador de base autorizado puede promover una cuenta registrada y verificada en `usuarios.rol`. Los permisos de una sesión se actualizan al volver a iniciar sesión.

### Frontend

En otra terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Abre la dirección que Vite indique, normalmente `http://localhost:5173`. Vite reenvía `/api/v1` al backend local.

## Ejecutar pruebas

Desde `backend`:

```powershell
mvn clean test
```

`GircIntegrationTest` usa H2 por defecto. Para repetir la prueba con MariaDB, crea un esquema desechable con nombre `girc_it_...` y configura `GIRC_TEST_MARIADB_URL` con URL JDBC de loopback, junto con `GIRC_TEST_MARIADB_USER` y `GIRC_TEST_MARIADB_PASSWORD`. La prueba ejecuta `create-drop` en ese esquema. El usuario de prueba necesita permisos solo en ese esquema. Ejecuta `mvn -Dtest=GircIntegrationTest test`.

Desde `frontend`:

```powershell
npm ci
npm run build
```

## Docker Compose

Copia `.env.example` a `.env`, cambia `DB_PASSWORD` por una contraseña local propia y levanta los servicios:

```powershell
Copy-Item .env.example .env
docker compose up --build -d
```

- Interfaz: `http://localhost`
- API: `http://localhost:8080/api/v1`
- MariaDB en DBeaver: driver MariaDB, host `127.0.0.1`, puerto `3307` por defecto y base `GIRC`. El usuario y la contraseña son `DB_USER` y `DB_PASSWORD` de tu `.env`.

Compose requiere `DB_PASSWORD` y usa un volumen MariaDB propio. Un puerto local distinto de 3306 permite mantener una instalación nativa en paralelo. La sesión viaja en una cookie HttpOnly. Para servir por HTTPS configura `GIRC_SESSION_COOKIE_SECURE=true` en el backend. Vite y Nginx hacen proxy bajo el mismo origen de la SPA.

GitHub Pages publica `site/` como maqueta estática. La aplicación conectada a la API se ejecuta con React y Spring Boot.

## Arquitectura y diseño — Parcial 2

- [Documento Maestro GIRC](docs/hito-2/Documento-Maestro-Parcial-2.md)
- [Documento consolidado PDF](docs/hito-2/Documento-Maestro-Parcial-2.pdf) · [Word](docs/hito-2/Documento-Maestro-Parcial-2.docx)
- [Diagramas C4 y UML renderizados](docs/hito-2/diagramas.md)
- [Diccionario de datos y mapeo JPA](docs/hito-2/persistencia/diccionario-datos.md)
- [ADRs](docs/hito-2/Documento-Maestro-Parcial-2.md#7-decisiones-arquitectónicas)
- [Guía de exportación PDF/Word](scripts/hito-2/README-exportacion.md)

## Proyecto integrador Hito 3

- [Escenarios Gherkin](docs/hito-1/escenarios-girc.feature) y [contrato OpenAPI](docs/hito-1/openapi.yaml)
- [Documento final](docs/hito-3/Documento-Final-Hito-3.md) y [PDF](docs/hito-3/Documento-Final-Hito-3.pdf)

## Estructura

El backend usa el paquete raíz `com.girc`. Una base vacía se inicializa con `usuarios`, `productos`, `pedidos`, `detalles_pedido` y el catálogo de demostración. `ddl-auto=update` conserva tablas y datos previos. Revisa y retira cuentas de demostración antiguas de bases compartidas mediante una operación de administración independiente.
