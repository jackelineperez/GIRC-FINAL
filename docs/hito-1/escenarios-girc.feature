# language: es
Característica: Inventario y pedidos comerciales de GIRC
  Como operador comercial
  Quiero consultar existencias y registrar pedidos
  Para registrar la venta y descontar inventario en una sola transacción

  # Evidencia: ProductoControllerTest, GircIntegrationTest.
  @RN-01.1 @RN-01.2
  Escenario: Alta por administración con SKU único
    Dado que inicié sesión como administrador y completé los datos válidos de un producto
    Cuando registro un SKU nuevo
    Entonces la API responde 201 y guarda el producto con su estado calculado
    Cuando intento registrar de nuevo el mismo SKU
    Entonces la API responde 409

  # Evidencia: PedidoServiceTest.crearPedido_CaminoFeliz_CalculaTotalYDescuentaStock.
  @RN-02.1 @RN-02.2 @RN-04.1
  Escenario: Registrar un pedido y actualizar el inventario
    Dado que inicié sesión y un producto tiene 10 unidades a 12,50 con stock mínimo de 6
    Cuando registro un pedido por 4 unidades con una clave nueva
    Entonces la API responde 201 con un total de 50,00 y estado Pendiente
    Y quedan 6 unidades en el inventario con estado Crítico

  # Evidencia: PedidoServiceTest y PedidoControllerTest, casos de stock insuficiente.
  @RN-02.1
  Escenario: Rechazar una cantidad mayor a la disponible
    Dado que inicié sesión y un producto tiene 2 unidades en stock
    Cuando solicito 3 unidades en un pedido
    Entonces la API responde 422 con código STOCK_INSUFICIENTE
    Y el stock se mantiene en 2 unidades

  # Evidencia: GircIntegrationTest.claveConcurrente_SoloUnPedidoDescuentaLasExistencias.
  @RNF-04
  Escenario: Evitar otro descuento al repetir la clave del pedido
    Dado que inicié sesión y un pedido ya se registró con mi clave de idempotencia
    Cuando reenvío la misma clave
    Entonces la API responde 409
    Y se conserva un solo pedido para esa clave

  # Evidencia: GircIntegrationTest.sesionReal_ProtegeCatalogoYSeparaPedidosPorPropietario.
  @RNF-03
  Escenario: Restringir el alta a administración
    Dado que inicié sesión como usuario sin rol de administración
    Cuando intento dar de alta un producto con un token CSRF válido
    Entonces la API responde 403
