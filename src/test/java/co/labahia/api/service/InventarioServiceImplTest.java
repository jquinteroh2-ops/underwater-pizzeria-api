package co.labahia.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.labahia.api.domain.exception.ReglaNegocioException;
import co.labahia.api.domain.exception.StockInsuficienteException;
import co.labahia.api.domain.model.Insumo;
import co.labahia.api.domain.model.MovimientoInventario;
import co.labahia.api.domain.model.TipoMovimiento;
import co.labahia.api.domain.model.UnidadMedida;
import co.labahia.api.dto.InsumoDtos.AjusteInventarioRequest;
import co.labahia.api.dto.InsumoDtos.EntradaInventarioRequest;
import co.labahia.api.dto.InsumoDtos.InsumoResponse;
import co.labahia.api.repository.InsumoRepository;
import co.labahia.api.repository.MovimientoInventarioRepository;
import co.labahia.api.service.impl.InventarioServiceImpl;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** Pruebas unitarias de los movimientos de stock: entradas, ajustes y el contrato con ventas. */
@ExtendWith(MockitoExtension.class)
class InventarioServiceImplTest {

    @Mock InsumoRepository insumos;
    @Mock MovimientoInventarioRepository movimientos;
    @InjectMocks InventarioServiceImpl servicio;

    Insumo queso;

    @BeforeEach
    void preparar() {
        queso = new Insumo("Queso mozzarella", "Lácteos", UnidadMedida.GRAMO, BigDecimal.valueOf(500));
        ReflectionTestUtils.setField(queso, "id", 1L);
        queso.ingresar(BigDecimal.valueOf(1000));
    }

    private MovimientoInventario movimientoGuardado() {
        ArgumentCaptor<MovimientoInventario> mov = ArgumentCaptor.forClass(MovimientoInventario.class);
        verify(movimientos).save(mov.capture());
        return mov.getValue();
    }

    @Test
    @DisplayName("RN-07: una entrada suma al stock y queda en el kardex como ENTRADA")
    void entrada() {
        when(insumos.findByIdParaActualizar(1L)).thenReturn(Optional.of(queso));

        InsumoResponse r = servicio.registrarEntrada(1L, new EntradaInventarioRequest(BigDecimal.valueOf(3000), "Compra factura 1520"));

        assertThat(r.cantidadActual()).isEqualByComparingTo("4000");
        assertThat(movimientoGuardado().getTipo()).isEqualTo(TipoMovimiento.ENTRADA);
    }

    @Test
    @DisplayName("Ajuste: el conteo físico fija la cantidad real y registra la diferencia")
    void ajuste() {
        when(insumos.findByIdParaActualizar(1L)).thenReturn(Optional.of(queso));

        servicio.ajustarPorConteo(1L, new AjusteInventarioRequest(BigDecimal.valueOf(870), "Conteo físico de cierre"));

        MovimientoInventario m = movimientoGuardado();
        assertThat(queso.getCantidadActual()).isEqualByComparingTo("870");
        assertThat(m.getTipo()).isEqualTo(TipoMovimiento.AJUSTE);
        assertThat(m.getCantidad()).isEqualByComparingTo("-130");
    }

    @Test
    @DisplayName("Contrato con ventas: una cantidad negativa descuenta el stock y deja el saldo en el kardex")
    void aplicarMovimientoDescuenta() {
        servicio.aplicarMovimiento(queso, TipoMovimiento.VENTA, BigDecimal.valueOf(-300), "Venta #1", 1L);

        assertThat(queso.getCantidadActual()).isEqualByComparingTo("700");
        assertThat(movimientoGuardado().getSaldo()).isEqualByComparingTo("700");
    }

    @Test
    @DisplayName("RN-03/RN-07: revertir una venta devuelve exactamente lo que salió en el kardex")
    void revierteVenta() {
        queso.descontar(BigDecimal.valueOf(300));   // stock 700, como queda después de la venta
        MovimientoInventario salida = new MovimientoInventario(queso, TipoMovimiento.VENTA,
                BigDecimal.valueOf(-300), "Venta #5", 5L);
        when(movimientos.findByVentaIdAndTipoOrderByIdAsc(5L, TipoMovimiento.VENTA)).thenReturn(List.of(salida));
        when(insumos.findByIdParaActualizar(1L)).thenReturn(Optional.of(queso));

        servicio.revertirVenta(5L, "Anulación de la venta #5: prueba");

        assertThat(queso.getCantidadActual()).isEqualByComparingTo("1000");
        MovimientoInventario anulacion = movimientoGuardado();
        assertThat(anulacion.getTipo()).isEqualTo(TipoMovimiento.ANULACION);
        assertThat(anulacion.getCantidad()).isEqualByComparingTo("300");
        assertThat(anulacion.getVentaId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("RN-03: una venta sin movimientos en el kardex no se puede revertir")
    void revertirVentaSinMovimientos() {
        when(movimientos.findByVentaIdAndTipoOrderByIdAsc(99L, TipoMovimiento.VENTA)).thenReturn(List.of());

        assertThatThrownBy(() -> servicio.revertirVenta(99L, "Anulación"))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("venta #99");
        verify(insumos, never()).findByIdParaActualizar(any());
    }

    @Test
    @DisplayName("RN-01: sin stock suficiente se lanza StockInsuficienteException y no se registra nada")
    void sinStock() {
        assertThatThrownBy(() -> servicio.aplicarMovimiento(queso, TipoMovimiento.VENTA, BigDecimal.valueOf(-1500), "Venta #2", 2L))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("Queso mozzarella");
        verify(movimientos, never()).save(any());
        assertThat(queso.getCantidadActual()).isEqualByComparingTo("1000");
    }
}
