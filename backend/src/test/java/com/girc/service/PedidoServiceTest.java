package com.girc.service;

import com.girc.domain.entity.Pedido;
import com.girc.domain.entity.Producto;
import com.girc.domain.enums.EstadoPedido;
import com.girc.domain.enums.EstadoProducto;
import com.girc.dto.CrearPedidoRequest;
import com.girc.dto.PedidoResumenResponse;
import com.girc.exception.ConflictoNegocioException;
import com.girc.exception.RecursoNoEncontradoException;
import com.girc.exception.StockInsuficienteException;
import com.girc.repository.PedidoRepository;
import com.girc.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PedidoServiceImpl pedidoService;

    @Test
    void crearPedido_CaminoFeliz_CalculaTotalYDescuentaStock() {
        // Arrange
        Producto producto = productoConStock(10, 6);
        CrearPedidoRequest request = request(4);
        when(pedidoRepository.existsByClaveIdempotencia("clave-001")).thenReturn(false);
        when(productoRepository.findByIdWithLock(1L)).thenReturn(Optional.of(producto));
        when(pedidoRepository.saveAndFlush(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido pedido = invocation.getArgument(0);
            pedido.setId(41L);
            return pedido;
        });

        // Act
        PedidoResumenResponse pedido = pedidoService.crearPedido(7L, request);

        // Assert
        assertThat(pedido.id()).isEqualTo(41L);
        assertThat(pedido.estado()).isEqualTo(EstadoPedido.PENDIENTE);
        assertThat(pedido.totalNeto()).isEqualByComparingTo("50.00");
        assertThat(pedido.idUsuario()).isEqualTo(7L);
        assertThat(producto.getStockActual()).isEqualTo(6);
        assertThat(producto.getEstado()).isEqualTo(EstadoProducto.CRITICO);
        verify(pedidoRepository, times(1)).saveAndFlush(any(Pedido.class));
        verify(eventPublisher, times(1)).publishEvent(any(PedidoCreadoEvent.class));
    }

    @Test
    void crearPedido_StockInsuficiente_LanzaExcepcionYNoGuardaNiNotifica() {
        // Arrange
        Producto producto = productoConStock(2, 1);
        CrearPedidoRequest request = request(3);
        when(pedidoRepository.existsByClaveIdempotencia("clave-001")).thenReturn(false);
        when(productoRepository.findByIdWithLock(1L)).thenReturn(Optional.of(producto));

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.crearPedido(7L, request))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("Stock insuficiente");
        assertThat(producto.getStockActual()).isEqualTo(2);
        verify(pedidoRepository, never()).saveAndFlush(any(Pedido.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void crearPedido_ProductoInexistente_Lanza404() {
        // Arrange
        CrearPedidoRequest request = request(1);
        when(pedidoRepository.existsByClaveIdempotencia("clave-001")).thenReturn(false);
        when(productoRepository.findByIdWithLock(1L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.crearPedido(7L, request))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("producto con id: 1");
        verify(pedidoRepository, never()).saveAndFlush(any(Pedido.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void crearPedido_ClaveIdempotenciaDuplicada_Lanza409SinConsultarProductos() {
        // Arrange
        CrearPedidoRequest request = request(1);
        when(pedidoRepository.existsByClaveIdempotencia("clave-001")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> pedidoService.crearPedido(7L, request))
                .isInstanceOf(ConflictoNegocioException.class)
                .hasMessageContaining("clave de idempotencia");
        verify(productoRepository, never()).findByIdWithLock(any());
        verify(pedidoRepository, never()).saveAndFlush(any(Pedido.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    private Producto productoConStock(int stock, int stockMinimo) {
        return Producto.builder()
                .id(1L)
                .sku("SKU-001")
                .nombreProducto("Cuaderno")
                .precioUnitario(new BigDecimal("12.50"))
                .stockActual(stock)
                .stockMinimo(stockMinimo)
                .estado(EstadoProducto.DISPONIBLE)
                .build();
    }

    @Test
    void crearPedido_OrdenaLosBloqueosYTraduceLaColisionDeMariaDb() {
        var primero = productoConStock(10, 6);
        var segundo = productoConStock(10, 6);
        segundo.setId(2L);
        when(productoRepository.findByIdWithLock(1L)).thenReturn(Optional.of(primero));
        when(productoRepository.findByIdWithLock(2L)).thenReturn(Optional.of(segundo));
        when(pedidoRepository.saveAndFlush(any(Pedido.class))).thenThrow(
                new DataIntegrityViolationException("Clave duplicada",
                        new SQLException("Duplicate entry", "23000", 1062)));
        var request = new CrearPedidoRequest("clave-001",
                List.of(new CrearPedidoRequest.Item(2L, 1), new CrearPedidoRequest.Item(1L, 1)));

        assertThatThrownBy(() -> pedidoService.crearPedido(7L, request))
                .isInstanceOf(ConflictoNegocioException.class)
                .hasMessageContaining("clave de idempotencia");
        var orden = inOrder(productoRepository);
        orden.verify(productoRepository).findByIdWithLock(1L);
        orden.verify(productoRepository).findByIdWithLock(2L);
        verify(eventPublisher, never()).publishEvent(any());
    }

    private CrearPedidoRequest request(int cantidad) {
        return new CrearPedidoRequest(
                "clave-001",
                java.util.List.of(new CrearPedidoRequest.Item(1L, cantidad)));
    }
}
