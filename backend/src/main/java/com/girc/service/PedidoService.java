package com.girc.service;

import com.girc.domain.entity.Pedido;
import com.girc.dto.CrearPedidoRequest;
import com.girc.dto.PedidoResumenResponse;
import com.girc.dto.UsuarioResponse;

import java.util.List;

public interface PedidoService {

    List<PedidoResumenResponse> listarPedidos(UsuarioResponse usuario);

    PedidoResumenResponse crearPedido(Long idUsuario, CrearPedidoRequest request);
}
