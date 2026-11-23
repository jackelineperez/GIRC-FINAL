package com.girc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.girc.domain.entity.Producto;
import com.girc.domain.entity.Usuario;
import com.girc.domain.enums.RolUsuario;
import com.girc.dto.CrearPedidoRequest;
import com.girc.exception.ConflictoNegocioException;
import com.girc.repository.ProductoRepository;
import com.girc.repository.UsuarioRepository;
import com.girc.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GircIntegrationTest {

    private static final String PASSWORD_TEST = "SoloFixture123!";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProductoRepository productos;
    @Autowired PasswordEncoder encoder;
    @Autowired PedidoService pedidos;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("GIRC_TEST_MARIADB_URL");
        if (url != null && !url.matches("jdbc:mariadb://127\\.0\\.0\\.1:[0-9]+/girc_it_[a-z0-9]+")) {
            throw new IllegalArgumentException("La prueba requiere una base desechable girc_it_* en loopback.");
        }
        boolean mariaDb = url != null;
        registry.add("spring.datasource.url", () -> mariaDb ? url : "jdbc:h2:mem:girc_it;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> mariaDb ? "org.mariadb.jdbc.Driver" : "org.h2.Driver");
        registry.add("spring.datasource.username", () -> mariaDb ? System.getenv("GIRC_TEST_MARIADB_USER") : "sa");
        registry.add("spring.datasource.password", () -> mariaDb ? System.getenv("GIRC_TEST_MARIADB_PASSWORD") : "");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.sql.init.mode", () -> mariaDb ? "always" : "never");
    }

    @Test
    void sesionReal_ProtegeCatalogoYSeparaPedidosPorPropietario() throws Exception {
        mvc.perform(get("/api/v1/pedidos")).andExpect(status().isUnauthorized());
        var visitante = new MockHttpSession();
        mvc.perform(post("/api/v1/auth/registro").session(visitante)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());

        String email = "operador@example.com";
        mvc.perform(escritura("/api/v1/auth/registro", visitante, Map.of(
                        "nombreCompleto", "Operador", "email", email, "password", PASSWORD_TEST,
                        "rol", "ADMINISTRADOR")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("USUARIO"));

        String idAnterior = visitante.getId();
        var login = mvc.perform(escritura("/api/v1/auth/login", visitante, Map.of(
                        "email", email, "password", PASSWORD_TEST)))
                .andExpect(status().isOk()).andReturn();
        var operador = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(operador.getId()).isNotEqualTo(idAnterior);
        long idOperador = usuarios.findByEmailIgnoreCase(email).orElseThrow().getId();
        mvc.perform(get("/api/v1/auth/sesion").session(operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(idOperador));

        mvc.perform(escritura("/api/v1/productos", operador, Map.of()))
                .andExpect(status().isForbidden());
        usuarios.save(Usuario.builder().nombreCompleto("Gestor").email("gestor@example.com")
                .password(encoder.encode(PASSWORD_TEST)).rol(RolUsuario.ADMINISTRADOR).build());
        MockHttpSession admin = iniciarSesion("gestor@example.com");
        var producto = mvc.perform(escritura("/api/v1/productos", admin, Map.of(
                        "sku", "INTEGRACION", "nombreProducto", "Cuaderno", "precioUnitario", 10,
                        "stockActual", 2, "stockMinimo", 1)))
                .andExpect(status().isCreated()).andReturn();
        long productoId = mapper.readTree(producto.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(escritura("/api/v1/pedidos", operador, Map.of(
                        "idUsuario", idOperador + 999L, "claveIdempotencia", "sesion-propietario",
                        "items", List.of(Map.of("idProducto", productoId, "cantidadSolicitada", 1)))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.idUsuario").value(idOperador));
        mvc.perform(get("/api/v1/pedidos").session(operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].idUsuario").value(idOperador));
        mvc.perform(get("/api/v1/pedidos").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.idUsuario == %d)]", idOperador).isNotEmpty());

        mvc.perform(escritura("/api/v1/auth/registro", new MockHttpSession(), Map.of(
                        "nombreCompleto", "Otro usuario", "email", "otro@example.com", "password", PASSWORD_TEST)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/pedidos").session(iniciarSesion("otro@example.com")))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(escritura("/api/v1/auth/logout", operador, Map.of()))
                .andExpect(status().isNoContent());
        assertThat(operador.isInvalid()).isTrue();
    }

    @Test
    void claveConcurrente_SoloUnPedidoDescuentaLasExistencias() throws Exception {
        var producto = productos.save(Producto.builder().sku("CONCURRENCIA")
                .nombreProducto("Papel").stockActual(1).stockMinimo(1)
                .precioUnitario(BigDecimal.ONE).build());
        var request = new CrearPedidoRequest(UUID.randomUUID().toString(),
                List.of(new CrearPedidoRequest.Item(producto.getId(), 1)));
        var barrera = new CyclicBarrier(2);
        Callable<Integer> comprar = () -> {
            barrera.await(10, TimeUnit.SECONDS);
            try {
                pedidos.crearPedido(100L, request);
                return 201;
            } catch (ConflictoNegocioException ex) {
                return 409;
            }
        };

        try (var executor = Executors.newFixedThreadPool(2)) {
            var primero = executor.submit(comprar);
            var segundo = executor.submit(comprar);
            assertThat(List.of(primero.get(15, TimeUnit.SECONDS), segundo.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(productos.findById(producto.getId()).orElseThrow().getStockActual()).isZero();
    }

    private MockHttpSession iniciarSesion(String email) throws Exception {
        var login = mvc.perform(escritura("/api/v1/auth/login", new MockHttpSession(),
                        Map.of("email", email, "password", PASSWORD_TEST)))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    private MockHttpServletRequestBuilder escritura(String ruta, MockHttpSession sesion, Object body)
            throws Exception {
        var response = mvc.perform(get("/api/v1/auth/csrf").session(sesion))
                .andExpect(status().isOk()).andReturn().getResponse();
        var csrf = mapper.readTree(response.getContentAsString());
        return post(ruta).session(sesion).header(csrf.get("headerName").asText(), csrf.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body));
    }
}
