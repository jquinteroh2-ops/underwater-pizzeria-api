package co.labahia.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.labahia.api.domain.exception.RecursoNoEncontradoException;
import co.labahia.api.domain.exception.ReglaNegocioException;
import co.labahia.api.domain.exception.StockInsuficienteException;
import co.labahia.api.domain.model.Insumo;
import co.labahia.api.domain.model.LineaReceta;
import co.labahia.api.domain.model.Producto;
import co.labahia.api.domain.model.TipoMovimiento;
import co.labahia.api.domain.model.UnidadMedida;
import co.labahia.api.domain.model.Venta;
import co.labahia.api.dto.VentaDtos.AnularVentaRequest;
import co.labahia.api.dto.VentaDtos.ItemVentaRequest;
import co.labahia.api.dto.VentaDtos.RegistrarVentaRequest;
import co.labahia.api.dto.VentaDtos.ResumenDiaResponse;
import co.labahia.api.dto.VentaDtos.VentaResponse;
import co.labahia.api.repository.InsumoRepository;
import co.labahia.api.repository.ProductoRepository;
import co.labahia.api.repository.VentaRepository;
import co.labahia.api.service.impl.VentaServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** Pruebas unitarias de ventas: el inventario se simula con el contrato MovimientoStockService. */
@ExtendWith(MockitoExtension.class)
class VentaServiceImplTest {

    @Mock VentaRepository ventas;
    @Mock ProductoRepository productos;
    @Mock InsumoRepository insumos;
    @Mock MovimientoStockService inventario;

    VentaServiceImpl servicio;
    Insumo queso;
    Producto hawaiana;
    Producto pepperoni;

    private static Producto producto(long id, String nombre, int precio, Insumo insumo, int gramos) {
        Producto p = new Producto(nombre, "Pizzas", BigDecimal.valueOf(precio));
        ReflectionTestUtils.setField(p, "id", id);
        p.definirReceta(List.of(new LineaReceta(insumo, BigDecimal.valueOf(gramos))));
        return p;
    }

    @BeforeEach
    void preparar() {
        servicio = new VentaServiceImpl(ventas, productos, insumos, inventario);
        queso = new Insumo("Queso mozzarella", "Lácteos", UnidadMedida.GRAMO, BigDecimal.valueOf(100));
        ReflectionTestUtils.setField(queso, "id", 1L);
        queso.ingresar(BigDecimal.valueOf(400));
        hawaiana = producto(10L, "Pizza Hawaiana", 32000, queso, 150);
        pepperoni = producto(11L, "Pizza Pepperoni", 34000, queso, 100);
    }

    @Test
    @DisplayName("RN-02: registrar una venta calcula el total y descuenta receta × cantidad (cantidad negativa)")
    void registraYDescuenta() {
        when(productos.findById(10L)).thenReturn(Optional.of(hawaiana));
        when(insumos.findByIdParaActualizar(1L)).thenReturn(Optional.of(queso));

        VentaResponse r = servicio.registrar(new RegistrarVentaRequest("Caja 1", List.of(new ItemVentaRequest(10L, 2))));

        assertThat(r.total()).isEqualByComparingTo("64000");
        verify(ventas).save(any());
        verify(inventario).aplicarMovimiento(eq(queso), eq(TipoMovimiento.VENTA),
                argThat(c -> c.compareTo(BigDecimal.valueOf(-300)) == 0), any(), any());
    }

    @Test
    @DisplayName("RN-02: dos productos que usan el mismo insumo se validan por la SUMA del consumo")
    void consumoAgrupado() {
        when(productos.findById(10L)).thenReturn(Optional.of(hawaiana));
        when(productos.findById(11L)).thenReturn(Optional.of(pepperoni));
        when(insumos.findByIdParaActualizar(1L)).thenReturn(Optional.of(queso));

        // 2 × 150 + 2 × 100 = 500 g > 400 g disponibles, aunque cada producto por separado sí alcanzaría
        assertThatThrownBy(() -> servicio.registrar(new RegistrarVentaRequest("Caja 1",
                List.of(new ItemVentaRequest(10L, 2), new ItemVentaRequest(11L, 2)))))
                .isInstanceOf(StockInsuficienteException.class);
    }

    @Test
    @DisplayName("RN-02: si un insumo no alcanza se rechaza TODA la venta y no se guarda nada")
    void stockInsuficiente() {
        when(productos.findById(10L)).thenReturn(Optional.of(hawaiana));
        when(insumos.findByIdParaActualizar(1L)).thenReturn(Optional.of(queso));

        assertThatThrownBy(() -> servicio.registrar(new RegistrarVentaRequest("Caja 1", List.of(new ItemVentaRequest(10L, 3)))))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("Queso mozzarella");
        verify(ventas, never()).save(any());
        verifyNoInteractions(inventario);
    }

    @Test
    @DisplayName("RN-05: un producto inactivo no se puede vender")
    void productoInactivo() {
        hawaiana.desactivar();
        when(productos.findById(10L)).thenReturn(Optional.of(hawaiana));

        assertThatThrownBy(() -> servicio.registrar(new RegistrarVentaRequest("Caja 1", List.of(new ItemVentaRequest(10L, 1)))))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("404: vender un producto que no existe responde 'no encontrado'")
    void productoInexistente() {
        when(productos.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.registrar(new RegistrarVentaRequest("Caja 1", List.of(new ItemVentaRequest(99L, 1)))))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    @DisplayName("RN-03: anular delega en el inventario la devolución exacta del kardex de la venta")
    void anulaYDevuelve() {
        Venta venta = new Venta("Caja 1");
        ReflectionTestUtils.setField(venta, "id", 5L);
        venta.agregarDetalle(hawaiana, 2);
        when(ventas.findById(5L)).thenReturn(Optional.of(venta));

        VentaResponse r = servicio.anular(5L, new AnularVentaRequest("El cliente canceló el pedido"));

        assertThat(r.estado()).isEqualTo("ANULADA");
        verify(inventario).revertirVenta(eq(5L), argThat(m -> m.contains("El cliente canceló el pedido")));
        verifyNoInteractions(insumos);
    }

    @Test
    @DisplayName("RN-03: una venta no se puede anular dos veces")
    void anularDosVeces() {
        Venta venta = new Venta("Caja 1");
        venta.agregarDetalle(hawaiana, 1);
        venta.anular("Error de digitación");
        when(ventas.findById(6L)).thenReturn(Optional.of(venta));

        assertThatThrownBy(() -> servicio.anular(6L, new AnularVentaRequest("Otra vez la misma")))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("Resumen: el total del día suma solo las ventas confirmadas")
    void resumen() {
        Venta confirmada = new Venta("Caja 1");
        confirmada.agregarDetalle(hawaiana, 2);
        Venta anulada = new Venta("Caja 1");
        anulada.agregarDetalle(pepperoni, 1);
        anulada.anular("Pedido duplicado");
        when(ventas.findByFechaBetweenOrderByFechaDesc(any(), any())).thenReturn(List.of(confirmada, anulada));

        ResumenDiaResponse r = servicio.resumenDelDia(LocalDate.now());

        assertThat(r.ventasConfirmadas()).isEqualTo(1);
        assertThat(r.ventasAnuladas()).isEqualTo(1);
        assertThat(r.totalVendido()).isEqualByComparingTo("64000");
        assertThat(r.productos()).singleElement().extracting("producto").isEqualTo("Pizza Hawaiana");
    }
}
