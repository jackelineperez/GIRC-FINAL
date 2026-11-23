package com.girc.controller;

import com.girc.domain.enums.RolUsuario;
import com.girc.dto.PedidoResumenResponse;
import com.girc.dto.UsuarioResponse;
import com.girc.domain.enums.EstadoPedido;
import com.girc.exception.ConflictoNegocioException;
import com.girc.exception.GlobalExceptionHandler;
import com.girc.config.SecurityConfig;
import com.girc.exception.RecursoNoEncontradoException;
import com.girc.exception.StockInsuficienteException;
import com.girc.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PedidoController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class PedidoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PedidoService pedidoService;

    @Test
    void crearPedido_CantidadCero_Retorna400AntesDeInvocarServicio() throws Exception {
        // Arrange
        String requestJson = """
                {
                  "claveIdempotencia": "clave-001",
                  "items": [
                    {"idProducto": 1, "cantidadSolicitada": 0}
                  ]
                }
                """;

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST_VALIDACION"))
                .andExpect(jsonPath("$.path").value("/api/v1/pedidos"));
        verify(pedidoService, never()).crearPedido(eq(7L), any());
    }

    @Test
    void crearPedido_CamposObligatoriosNulos_Retorna400AntesDeInvocarServicio() throws Exception {
        // Arrange
        String requestJson = """
                {
                  "claveIdempotencia": " ",
                  "items": [
                    {"idProducto": null, "cantidadSolicitada": null}
                  ]
                }
                """;

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST_VALIDACION"));
        verify(pedidoService, never()).crearPedido(eq(7L), any());
    }

    @Test
    void crearPedido_SinItems_Retorna400AntesDeInvocarServicio() throws Exception {
        // Arrange
        String requestJson = """
                {
                  "claveIdempotencia": "clave-001",
                  "items": []
                }
                """;

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verify(pedidoService, never()).crearPedido(eq(7L), any());
    }

    @Test
    void crearPedido_ProductoInexistente_Retorna404ConErrorResponse() throws Exception {
        // Arrange
        String mensaje = "No se encontró el producto con id: 1";
        when(pedidoService.crearPedido(eq(7L), any())).thenThrow(new RecursoNoEncontradoException(mensaje));

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestValido()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND_RECURSO"))
                .andExpect(jsonPath("$.message").value(mensaje))
                .andExpect(jsonPath("$.path").value("/api/v1/pedidos"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void crearPedido_StockInsuficiente_Retorna422ConErrorResponse() throws Exception {
        // Arrange
        when(pedidoService.crearPedido(eq(7L), any()))
                .thenThrow(new StockInsuficienteException("Stock insuficiente para el producto Cuaderno."));
        String requestJson = requestValido();

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("STOCK_INSUFICIENTE"))
                .andExpect(jsonPath("$.message").value("Stock insuficiente para el producto Cuaderno."))
                .andExpect(jsonPath("$.path").value("/api/v1/pedidos"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void crearPedido_ClaveIdempotenciaDuplicada_Retorna409ConErrorResponse() throws Exception {
        // Arrange
        when(pedidoService.crearPedido(eq(7L), any()))
                .thenThrow(new ConflictoNegocioException("La clave de idempotencia ya fue utilizada."));

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestValido()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICTO_NEGOCIO"))
                .andExpect(jsonPath("$.message").value("La clave de idempotencia ya fue utilizada."))
                .andExpect(jsonPath("$.path").value("/api/v1/pedidos"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void crearPedido_Valido_Retorna201Created() throws Exception {
        // Arrange
        var pedido = new PedidoResumenResponse(41L, "ORD-TEST", 7L, BigDecimal.ZERO,
                EstadoPedido.PENDIENTE, OffsetDateTime.now());
        when(pedidoService.crearPedido(eq(7L), any())).thenReturn(pedido);

        // Act & Assert
        mockMvc.perform(pedidoAutenticado()
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestValido()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.estado").value("Pendiente"));
    }

    private MockHttpServletRequestBuilder pedidoAutenticado() {
        var usuario = new UsuarioResponse(7L, "Operador", "operador@example.com", RolUsuario.USUARIO,
                OffsetDateTime.now());
        var identity = UsernamePasswordAuthenticationToken.authenticated(usuario, null,
                List.of(new SimpleGrantedAuthority("ROLE_USUARIO")));
        return post("/api/v1/pedidos").with(authentication(identity)).with(csrf());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void crearPedido_ClaveLargaOItemNulo_Retorna400(boolean claveLarga) throws Exception {
        String clave = claveLarga ? "a".repeat(101) : "clave-001";
        String item = claveLarga ? "{\"idProducto\":1,\"cantidadSolicitada\":1}" : "null";
        String body = "{\"claveIdempotencia\":\"%s\",\"items\":[%s]}".formatted(clave, item);

        mockMvc.perform(pedidoAutenticado().contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST_VALIDACION"));
        verify(pedidoService, never()).crearPedido(any(), any());
    }

    private String requestValido() {
        return """
                {
                  "claveIdempotencia": "clave-001",
                  "items": [
                    {"idProducto": 1, "cantidadSolicitada": 2}
                  ]
                }
                """;
    }
}
