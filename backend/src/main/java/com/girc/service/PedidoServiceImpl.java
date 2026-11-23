package com.girc.service;

import com.girc.domain.entity.DetallePedido;
import com.girc.domain.entity.Pedido;
import com.girc.domain.entity.Producto;
import com.girc.domain.enums.EstadoPedido;
import com.girc.domain.enums.EstadoProducto;
import com.girc.domain.enums.RolUsuario;
import com.girc.dto.CrearPedidoRequest;
import com.girc.dto.PedidoResumenResponse;
import com.girc.dto.UsuarioResponse;
import com.girc.exception.ConflictoNegocioException;
import com.girc.exception.RecursoNoEncontradoException;
import com.girc.exception.StockInsuficienteException;
import com.girc.repository.PedidoRepository;
import com.girc.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PedidoServiceImpl implements PedidoService {

    private static final String CLAVE_REPETIDA = "Ya existe un pedido con la clave de idempotencia indicada.";
    private final ProductoRepository productoRepository;
    private final PedidoRepository pedidoRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<PedidoResumenResponse> listarPedidos(UsuarioResponse usuario) {
        List<Pedido> pedidos = usuario.rol() == RolUsuario.ADMINISTRADOR
                ? pedidoRepository.findAllByOrderByFechaCreacionDesc()
                : pedidoRepository.findAllByIdUsuarioOrderByFechaCreacionDesc(usuario.id());
        return pedidos.stream().map(this::resumir).toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoResumenResponse crearPedido(Long idUsuario, CrearPedidoRequest request) {
        verificarClaveDisponible(request.claveIdempotencia());

        Map<Long, Producto> productosPorId = new HashMap<>();
        request.items().stream().map(CrearPedidoRequest.Item::idProducto).distinct().sorted()
                .forEach(id -> productosPorId.put(id, productoRepository.findByIdWithLock(id)
                        .orElseThrow(() -> new RecursoNoEncontradoException(
                                "No se encontró el producto con id: " + id))));
        verificarClaveDisponible(request.claveIdempotencia());
        Map<Long, Integer> stockRestantePorProducto = new HashMap<>();
        List<DetallePedido> detalles = new ArrayList<>();
        BigDecimal totalNeto = BigDecimal.ZERO;

        for (CrearPedidoRequest.Item item : request.items()) {
            Long idProducto = item.idProducto();
            Producto producto = productosPorId.get(idProducto);
            int stockRestante = stockRestantePorProducto.getOrDefault(idProducto, producto.getStockActual());
            if (item.cantidadSolicitada() > stockRestante) {
                throw new StockInsuficienteException(
                        "Stock insuficiente para el producto " + producto.getNombreProducto()
                                + ". Disponible: " + stockRestante
                                + ", solicitado: " + item.cantidadSolicitada());
            }

            int nuevoStock = stockRestante - item.cantidadSolicitada();
            stockRestantePorProducto.put(idProducto, nuevoStock);

            BigDecimal subtotal = producto.getPrecioUnitario()
                    .multiply(BigDecimal.valueOf(item.cantidadSolicitada()));
            totalNeto = totalNeto.add(subtotal);
            detalles.add(DetallePedido.builder()
                    .producto(producto)
                    .cantidadSolicitada(item.cantidadSolicitada())
                    .precioUnitario(producto.getPrecioUnitario())
                    .subtotal(subtotal)
                    .build());
        }

        stockRestantePorProducto.forEach((idProducto, stockRestante) -> {
            Producto producto = productosPorId.get(idProducto);
            producto.setStockActual(stockRestante);
            producto.setEstado(EstadoProducto.desdeStock(producto.getStockActual(), producto.getStockMinimo()));
        });

        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);
        Pedido pedido = Pedido.builder()
                .codigoOrden("ORD-" + UUID.randomUUID().toString().toUpperCase())
                .idUsuario(idUsuario)
                .claveIdempotencia(request.claveIdempotencia())
                .totalNeto(totalNeto)
                .estado(EstadoPedido.PENDIENTE)
                .fechaCreacion(ahora)
                .detalles(detalles)
                .build();
        detalles.forEach(detalle -> detalle.setPedido(pedido));

        Pedido pedidoGuardado;
        try {
            pedidoGuardado = pedidoRepository.saveAndFlush(pedido);
        } catch (DataIntegrityViolationException ex) {
            if (esDuplicado(ex)) {
                throw new ConflictoNegocioException(CLAVE_REPETIDA);
            }
            throw ex;
        }
        eventPublisher.publishEvent(new PedidoCreadoEvent(
                pedidoGuardado.getId(),
                pedidoGuardado.getCodigoOrden(),
                pedidoGuardado.getIdUsuario(),
                pedidoGuardado.getTotalNeto(),
                pedidoGuardado.getFechaCreacion()));

        return resumir(pedidoGuardado);
    }

    private PedidoResumenResponse resumir(Pedido pedido) {
        return new PedidoResumenResponse(pedido.getId(), pedido.getCodigoOrden(), pedido.getIdUsuario(),
                pedido.getTotalNeto(), pedido.getEstado(), pedido.getFechaCreacion());
    }

    private void verificarClaveDisponible(String clave) {
        if (pedidoRepository.existsByClaveIdempotencia(clave)) {
            throw new ConflictoNegocioException(CLAVE_REPETIDA);
        }
    }

    private boolean esDuplicado(DataIntegrityViolationException ex) {
        if (ex instanceof DuplicateKeyException) {
            return true;
        }
        for (Throwable cause = ex.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql
                    && (sql.getErrorCode() == 1062 || "23505".equals(sql.getSQLState()))) {
                return true;
            }
        }
        return false;
    }
}
