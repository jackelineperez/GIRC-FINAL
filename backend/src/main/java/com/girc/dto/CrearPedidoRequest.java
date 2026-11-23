package com.girc.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CrearPedidoRequest(
        @NotBlank(message = "El campo claveIdempotencia es obligatorio")
        @Size(max = 100, message = "La clave de idempotencia no puede superar 100 caracteres")
        String claveIdempotencia,

        @NotEmpty(message = "El pedido debe contener al menos un ítem")
        @Valid
        List<@NotNull(message = "El pedido no admite ítems nulos") Item> items
) {

    public record Item(
            @NotNull(message = "El campo idProducto es obligatorio")
            Long idProducto,

            @NotNull(message = "El campo cantidadSolicitada es obligatorio")
            @Min(value = 1, message = "La cantidad solicitada mínima es 1")
            Integer cantidadSolicitada
    ) {
    }
}
