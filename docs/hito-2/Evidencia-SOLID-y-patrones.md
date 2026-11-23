# Evidencia comentada de SOLID, patrones y persistencia

Los extractos omiten imports y partes señaladas. Los comentarios explican el código existente.

## SRP y DIP

```java
@RequiredArgsConstructor // Lombok genera el constructor para el campo final.
public class PedidoController {
    private final PedidoService pedidoService; // Contrato que usa el controlador.

    @PostMapping
    public ResponseEntity<PedidoResumenResponse> crearPedido(
            @AuthenticationPrincipal UsuarioResponse usuario,
            @Valid @RequestBody CrearPedidoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoService.crearPedido(usuario.id(), request));
    }
}
```

El servicio también usa `@RequiredArgsConstructor` e inyecta `ProductoRepository`, `PedidoRepository` y `ApplicationEventPublisher`. La inversión de dependencias se observa entre controlador y servicio. La capa de aplicación usa Spring Data y Spring Events. El controlador delega la lógica comercial y obtiene la identidad del principal. [Controlador](../../backend/src/main/java/com/girc/controller/PedidoController.java), [servicio](../../backend/src/main/java/com/girc/service/PedidoServiceImpl.java).

## DTO y validación de entrada

```java
@NotEmpty(message = "El pedido debe contener al menos un ítem")
@Valid // Valida los objetos Item contenidos en la lista.
List<@NotNull(message = "El pedido no admite ítems nulos") Item> items
```

`CrearPedidoRequest` exige una clave no blanca de hasta 100 caracteres, una lista no vacía con ítems no nulos, ID de producto presente y cantidad mínima de 1. `PedidoResumenResponse` define la salida. [DTO de entrada](../../backend/src/main/java/com/girc/dto/CrearPedidoRequest.java), [DTO de salida](../../backend/src/main/java/com/girc/dto/PedidoResumenResponse.java).

## Repository y bloqueo

```java
public interface ProductoRepository extends JpaRepository<Producto, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) // Bloqueo de la fila durante la transacción.
    @Query("SELECT p FROM Producto p WHERE p.id = :id")
    Optional<Producto> findByIdWithLock(@Param("id") Long id);
}
```

`PedidoRepository` hereda `saveAndFlush` y agrega consultas de idempotencia e historial por usuario. El servicio bloquea por ID ascendente. La integración ejecuta dos transacciones con la misma clave contra MariaDB. [ProductoRepository](../../backend/src/main/java/com/girc/repository/ProductoRepository.java), [PedidoRepository](../../backend/src/main/java/com/girc/repository/PedidoRepository.java).

## Transacción y evento de aplicación

```java
@Override
@Transactional(isolation = Isolation.READ_COMMITTED)
public PedidoResumenResponse crearPedido(Long idUsuario, CrearPedidoRequest request) {
    // Se omiten consulta de clave, validaciones y construcción de las entidades.
    // saveAndFlush detecta una colisión de unicidad antes de publicar.
    // Se omite el bloque catch que traduce la colisión a conflicto.
    Pedido pedidoGuardado = pedidoRepository.saveAndFlush(pedido);
    // Publicación durante la transacción, antes de que Spring intente el commit.
    eventPublisher.publishEvent(new PedidoCreadoEvent(
            pedidoGuardado.getId(),
            pedidoGuardado.getCodigoOrden(),
            pedidoGuardado.getIdUsuario(),
            pedidoGuardado.getTotalNeto(),
            pedidoGuardado.getFechaCreacion()));

    return resumir(pedidoGuardado);
}
```

Hibernate sincroniza los cambios de productos administrados y la cascada persiste el detalle. La unidad de trabajo revierte ante las excepciones de negocio. La publicación en memoria corresponde al lado emisor de Observer. El evento de pedido carece de consumidor y de garantía de entrega durable. [Servicio](../../backend/src/main/java/com/girc/service/PedidoServiceImpl.java), [evento](../../backend/src/main/java/com/girc/service/PedidoCreadoEvent.java).

## Manejo centralizado de errores

```java
@RestControllerAdvice // Spring MVC descubre los manejadores de excepción.
public class GlobalExceptionHandler {
    // Se omiten los demás manejadores y la construcción común de ErrorResponse.
    @ExceptionHandler(StockInsuficienteException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientStock(
            StockInsuficienteException ex,
            HttpServletRequest request
    ) {
        return buildError(HttpStatus.UNPROCESSABLE_ENTITY, "STOCK_INSUFICIENTE", ex.getMessage(), request);
    }
}
```

El servicio expresa el rechazo mediante una excepción y el advice determina HTTP 422. Los demás manejadores cubren entrada inválida, producto ausente y clave existente. El Builder de Lombok facilita crear entidades. La implementación carece de Factory de dominio explícita y Strategy en este flujo. [Advice](../../backend/src/main/java/com/girc/exception/GlobalExceptionHandler.java).

## Persistencia: enumeraciones seguras e índices JPA

```java
@Entity
@Table(
        name = "productos",
        indexes = {
                @Index(name = "idx_productos_estado_stock", columnList = "estado, stock_actual")
        }
)
public class Producto {
    // Se omiten los demás atributos de catálogo y existencias.
    @NotNull
    @Enumerated(EnumType.STRING) // Persiste el nombre del enum, evitando fragilidad por ordinal.
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EstadoProducto estado = EstadoProducto.DISPONIBLE;
}
```

`Pedido` aplica el mismo patrón con `EstadoPedido` e índice compuesto `(id_usuario, fecha_creacion)`, y `DetallePedido` declara índices sobre sus llaves foráneas `pedido_id` y `producto_id` junto con relaciones `FetchType.LAZY`. Ambas enumeraciones usan `@JsonValue` para mantener compatibilidad con las etiquetas esperadas por el frontend (`Disponible`, `Crítico`, `Agotado`, `Pendiente`). [Producto](../../backend/src/main/java/com/girc/domain/entity/Producto.java), [Pedido](../../backend/src/main/java/com/girc/domain/entity/Pedido.java), [DetallePedido](../../backend/src/main/java/com/girc/domain/entity/DetallePedido.java).
