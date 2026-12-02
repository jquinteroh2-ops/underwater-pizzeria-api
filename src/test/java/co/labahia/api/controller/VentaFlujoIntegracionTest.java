package co.labahia.api.controller;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/** Prueba de integración de punta a punta: HTTP → controlador → servicio → JPA → H2 en memoria. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class VentaFlujoIntegracionTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private long crear(String url, String cuerpo) throws Exception {
        String r = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(r).get("id").asLong();
    }

    @Test
    @DisplayName("Integración: flujo completo insumos → producto con receta → venta → descuento → anulación → devolución")
    void flujoCompleto() throws Exception {
        long queso = crear("/api/v1/insumos", """
                {"nombre":"Queso mozzarella","categoria":"Lácteos","unidad":"GRAMO","cantidadInicial":1000,"stockMinimo":300}""");
        long caja = crear("/api/v1/insumos", """
                {"nombre":"Caja mediana","categoria":"Empaques","unidad":"UNIDAD","cantidadInicial":10,"stockMinimo":2}""");
        long pizza = crear("/api/v1/productos", """
                {"nombre":"Pizza de queso","categoria":"Pizzas","precio":28000,
                 "receta":[{"insumoId":%d,"cantidadPorUnidad":200},{"insumoId":%d,"cantidadPorUnidad":1}]}""".formatted(queso, caja));

        mvc.perform(get("/api/v1/productos/{id}/disponibilidad", pizza))
                .andExpect(jsonPath("$.unidadesPosibles").value(5))
                .andExpect(jsonPath("$.insumoLimitante").value("Queso mozzarella"));

        String venta = mvc.perform(post("/api/v1/ventas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cajero\":\"Caja 1\",\"items\":[{\"productoId\":%d,\"cantidad\":4}]}".formatted(pizza)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(112000))
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"))
                .andReturn().getResponse().getContentAsString();
        long ventaId = json.readTree(venta).get("id").asLong();

        mvc.perform(get("/api/v1/insumos/{id}", queso))
                .andExpect(jsonPath("$.cantidadActual").value(200))       // 1000 - 4 × 200
                .andExpect(jsonPath("$.enAlerta").value(true));           // 200 <= 300
        mvc.perform(get("/api/v1/insumos/alertas")).andExpect(jsonPath("$[*].nombre", hasItem("Queso mozzarella")));

        // Stock insuficiente: 2 pizzas necesitan 400 g y quedan 200 g → 409 y nada cambia
        mvc.perform(post("/api/v1/ventas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cajero\":\"Caja 1\",\"items\":[{\"productoId\":%d,\"cantidad\":2}]}".formatted(pizza)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje", containsString("Queso mozzarella")));
        mvc.perform(get("/api/v1/insumos/{id}", caja)).andExpect(jsonPath("$.cantidadActual").value(6));

        // Anulación: devuelve los insumos y queda en el kardex
        mvc.perform(post("/api/v1/ventas/{id}/anulacion", ventaId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Pedido cancelado por el cliente\"}"))
                .andExpect(jsonPath("$.estado").value("ANULADA"));
        mvc.perform(get("/api/v1/insumos/{id}", queso)).andExpect(jsonPath("$.cantidadActual").value(1000));
        mvc.perform(get("/api/v1/insumos/{id}/movimientos", queso))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].tipo").value("ANULACION"));
        mvc.perform(post("/api/v1/ventas/{id}/anulacion", ventaId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Otra vez la misma\"}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(get("/api/v1/ventas/resumen"))
                .andExpect(jsonPath("$.ventasConfirmadas").value(0))
                .andExpect(jsonPath("$.ventasAnuladas").value(1));
    }

    @Test
    @DisplayName("Regresión RN-03: anular devuelve lo consumido aunque la receta cambie después de la venta")
    void anulacionConRecetaModificada() throws Exception {
        long queso = crear("/api/v1/insumos", """
                {"nombre":"Queso regresión","categoria":"Lácteos","unidad":"GRAMO","cantidadInicial":1000,"stockMinimo":0}""");
        long pizza = crear("/api/v1/productos", """
                {"nombre":"Pizza regresión","categoria":"Pizzas","precio":20000,
                 "receta":[{"insumoId":%d,"cantidadPorUnidad":100}]}""".formatted(queso));

        String venta = mvc.perform(post("/api/v1/ventas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cajero\":\"Caja 1\",\"items\":[{\"productoId\":%d,\"cantidad\":2}]}".formatted(pizza)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long ventaId = json.readTree(venta).get("id").asLong();

        mvc.perform(get("/api/v1/insumos/{id}", queso)).andExpect(jsonPath("$.cantidadActual").value(800));

        // La receta cambia después de la venta: 100 g por pizza -> 50 g
        mvc.perform(put("/api/v1/productos/{id}", pizza).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nombre":"Pizza regresión","categoria":"Pizzas","precio":20000,
                         "receta":[{"insumoId":%d,"cantidadPorUnidad":50}]}""".formatted(queso)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/ventas/{id}/anulacion", ventaId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Pedido cancelado después del cambio de receta\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));

        // Debe devolver los 200 g que salieron realmente, no los 100 g de la receta nueva
        mvc.perform(get("/api/v1/insumos/{id}", queso)).andExpect(jsonPath("$.cantidadActual").value(1000));
        mvc.perform(get("/api/v1/insumos/{id}/movimientos", queso))
                .andExpect(jsonPath("$[0].tipo").value("ANULACION"))
                .andExpect(jsonPath("$[0].cantidad").value(200));
    }

    @Test
    @DisplayName("Integración: validaciones JSON inválido 400, duplicado 409, inexistente 404")
    void errores() throws Exception {
        mvc.perform(post("/api/v1/insumos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\",\"categoria\":\"X\",\"unidad\":\"GRAMO\",\"cantidadInicial\":-1,\"stockMinimo\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles", hasSize(2)));
        String harina = "{\"nombre\":\"Harina\",\"categoria\":\"Secos\",\"unidad\":\"GRAMO\",\"cantidadInicial\":0,\"stockMinimo\":0}";
        crear("/api/v1/insumos", harina);
        mvc.perform(post("/api/v1/insumos").contentType(MediaType.APPLICATION_JSON).content(harina))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/productos/999")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/insumos/1/entradas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\":0,\"motivo\":\"Compra\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Integración: actualizar la receta cambiando la cantidad de un insumo que ya estaba (regresión)")
    void actualizaReceta() throws Exception {
        long queso = crear("/api/v1/insumos", """
                {"nombre":"Queso","categoria":"Lácteos","unidad":"GRAMO","cantidadInicial":1000,"stockMinimo":0}""");
        long harina = crear("/api/v1/insumos", """
                {"nombre":"Harina","categoria":"Secos","unidad":"GRAMO","cantidadInicial":1000,"stockMinimo":0}""");
        long pizza = crear("/api/v1/productos", """
                {"nombre":"Pizza","categoria":"Pizzas","precio":20000,
                 "receta":[{"insumoId":%d,"cantidadPorUnidad":100},{"insumoId":%d,"cantidadPorUnidad":200}]}""".formatted(queso, harina));
        mvc.perform(put("/api/v1/productos/{id}", pizza).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nombre":"Pizza","categoria":"Pizzas","precio":22000,
                         "receta":[{"insumoId":%d,"cantidadPorUnidad":150}]}""".formatted(queso)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(22000))
                .andExpect(jsonPath("$.receta", hasSize(1)))
                .andExpect(jsonPath("$.receta[0].cantidadPorUnidad").value(150));
    }

    @Test
    @DisplayName("Integración: Swagger/OpenAPI y health están publicados")
    void documentacion() throws Exception {
        JsonNode api = json.readTree(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(api.get("paths").has("/api/v1/ventas")).isTrue();
        mvc.perform(get("/actuator/health")).andExpect(jsonPath("$.status").value("UP"));
    }
}
