# ADR-002: Transacciones y bloqueo pesimista de existencias

- **Estado:** Aceptada
- **Fecha:** 2026-11-21

## Contexto y problema

En la creación de pedidos comerciales, dos o más transacciones simultáneas pueden competir por las últimas unidades de un mismo producto. Sin control de concurrencia y atomicidad, el sistema podría aprobar ventas por encima del stock real (sobreventa) o dejar un pedido guardado sin descontar existencias ante un fallo intermedio. Además, un reintento de red con la misma solicitud no debe duplicar la orden.

## Alternativas evaluadas

1. Transacción local `@Transactional` con bloqueo pesimista JPA (`LockModeType.PESSIMISTIC_WRITE`) y verificación previa de clave de idempotencia.
2. Bloqueo optimista con `@Version` en `Producto` y lógica de reintentos ante `OptimisticLockException`.
3. Actualización SQL condicional (`UPDATE productos SET stock_actual = stock_actual - :cant WHERE id = :id AND stock_actual >= :cant`) comprobando filas afectadas.

## Decisión tomada

`PedidoServiceImpl.crearPedido()` usa `READ_COMMITTED` y toma un bloqueo `PESSIMISTIC_WRITE` por producto en orden ascendente de ID. Consulta la clave antes y después de tomar los bloqueos. Valida el consumo acumulado, descuenta existencias y usa `saveAndFlush` para detectar colisiones de unicidad antes de publicar `PedidoCreadoEvent`. El conflicto se convierte en 409 y revierte los cambios de la transacción.

## Consecuencias y trade-offs

- **Positivas:** garantiza atomicidad ACID entre inventario, pedido y detalles; evita sobreventa manteniendo la fila bloqueada durante la validación y actualización; simplifica el servicio al no requerir bucles de reintento manual.
- **Negativas:** reduce el paralelismo cuando muchas transacciones compiten simultáneamente por el mismo producto caliente; el evento `PedidoCreadoEvent` se publica en memoria antes del commit y carece aún de consumidor persistente.
- **Riesgos y pendientes:** el orden estable reduce el riesgo de interbloqueos. Queda medir tiempos de espera con pedidos de múltiples productos.
- **Verificación:** Mockito comprueba el orden de bloqueo y la traducción del duplicado. H2 verifica el modo de bloqueo y la restricción. La integración con MariaDB comprueba una creación, un conflicto y un solo descuento ante dos peticiones con la misma clave.
