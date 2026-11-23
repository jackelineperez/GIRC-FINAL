# ADR-003 · MariaDB y Spring Data JPA

- **Estado:** Aceptada
- **Fecha:** 2026-11-22

## Contexto y problema

El sistema necesita relaciones referenciales entre pedidos, detalles y productos, unicidad de SKU/idempotencia y transacciones con bloqueo de filas. También se busca una base embebida para pruebas.

## Alternativas evaluadas

1. MariaDB + Spring Data JPA/Hibernate.
2. PostgreSQL + JPA.
3. Base documental con consistencia de stock gestionada por aplicación.

## Decisión tomada

MariaDB es el motor objetivo. Compose usa la serie 11.4 y la API usa el driver MariaDB JDBC. DBeaver se conecta al puerto publicado en loopback. JPA mapea usuarios, productos, pedidos y detalles. H2 sirve para pruebas rápidas.

## Consecuencias y trade-offs

- **Positivas:** ACID, FKs, importes GIRC en `BigDecimal/NUMERIC(12,2)` y soporte de bloqueos.
- **Negativas:** `data.sql` usa `INSERT IGNORE` de MariaDB. La prueba con H2 desactiva ese script porque prepara sus propios datos.
- **Riesgo:** `ddl-auto=update` agrega o actualiza el esquema según los mapeos y conserva tablas preexistentes. La depuración de instalaciones previas requiere una migración controlada.
- **Verificación:** H2 cubre el bloqueo solicitado y las restricciones. La integración se ejecutó con MariaDB 12.2 en una instancia aislada y verificó el arranque y la creación concurrente con una clave repetida.
- **Siguiente paso:** versionar el DDL y ejecutar la comprobación en CI también con la imagen seleccionada para Compose.
