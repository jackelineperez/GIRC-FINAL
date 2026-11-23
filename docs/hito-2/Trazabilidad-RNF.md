# Trazabilidad de requisitos no funcionales

Se conservan los IDs del Taller 3. El Taller 12 reutiliza RNF-04 para idempotencia y RNF-05 para auditoría.

| RNF del Taller 3 | Objetivo propuesto | Mecanismo observado | Verificación pendiente |
|---|---|---|---|
| RNF-01 · Rendimiento | Catálogo P95 < 300 ms con 150 consultas concurrentes | `GET /productos` llama `findAll()`, la SPA filtra en cliente | Carga sobre la ruta real, paginación, proyecciones e índices según resultados |
| RNF-02 · Concurrencia | Cero sobreventa y rechazo < 200 ms | Transacción, bloqueo ordenado, stock acumulado y prueba concurrente en MariaDB | Medir latencia y carga con varios productos |
| RNF-03 · Seguridad | 429 < 150 ms y bloqueo de 15 min tras 5 fallos | Sesión HTTP, autorización de API, CSRF y contraseñas BCrypt | Límite de intentos de login y medición |
| RNF-04 · Resiliencia | Confirmación < 500 ms, cero rollbacks por SMTP y hasta 3 reintentos | Publicación de evento en memoria dentro de la transacción | Listener de pedido, transporte, política de reintentos y prueba de fallos |
| RNF-05 · Usabilidad | Botón deshabilitado < 100 ms y máximo un POST con latencia > 300 ms | React bloquea el envío simultáneo y reutiliza la clave al reintentar el mismo carrito | Medición E2E con doble clic y latencia |

| Uso adicional en Taller 12 | Estado observado |
|---|---|
| RNF-01 · KPI en menos de 300 ms | Endpoint de KPI pendiente |
| RNF-04 · Idempotencia | Consulta antes y después de bloquear, UQ y respuesta 409. React conserva la clave mientras el carrito abierto corresponde a la misma operación. |
| RNF-05 · Auditoría | Filtro local y exportación CSV desde React para administración. Auditoría persistida y exportación XLSX quedan pendientes. |
