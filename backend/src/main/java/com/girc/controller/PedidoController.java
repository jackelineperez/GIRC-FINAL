package com.girc.controller;

import com.girc.dto.CrearPedidoRequest;
import com.girc.dto.PedidoResumenResponse;
import com.girc.dto.UsuarioResponse;
import com.girc.service.PedidoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;

    @GetMapping
    public ResponseEntity<List<PedidoResumenResponse>> listarPedidos(@AuthenticationPrincipal UsuarioResponse usuario) {
        return ResponseEntity.ok(pedidoService.listarPedidos(usuario));
    }

    @PostMapping
    public ResponseEntity<PedidoResumenResponse> crearPedido(@AuthenticationPrincipal UsuarioResponse usuario,
                                                             @Valid @RequestBody CrearPedidoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.crearPedido(usuario.id(), request));
    }
}
