package co.labahia.api.service;

import co.labahia.api.domain.model.Insumo;
import co.labahia.api.domain.model.TipoMovimiento;
import java.math.BigDecimal;

/**
 * Contrato entre módulos: lo único que el módulo de ventas necesita del inventario.
 *
 * <p>Principio de segregación de interfaces (ISP): ventas no depende de todo el servicio de inventario,
 * solo de esta operación. La implementa el módulo de insumos e inventario.
 */
public interface MovimientoStockService {

    /**
     * Cambia el stock de un insumo (ya bloqueado para escritura) y deja el movimiento en el kardex (RN-07).
     *
     * @param insumo   insumo obtenido con {@code InsumoRepository.findByIdParaActualizar}
     * @param tipo     VENTA, ANULACION, etc.
     * @param cantidad positiva si entra al inventario, negativa si sale
     * @param motivo   texto que queda en el kardex
     * @param ventaId  venta relacionada, o {@code null}
     */
    void aplicarMovimiento(Insumo insumo, TipoMovimiento tipo, BigDecimal cantidad, String motivo, Long ventaId);

    /**
     * Revierte exactamente los movimientos de tipo {@link TipoMovimiento#VENTA} registrados para una venta.
     *
     * <p>Se apoya en el kardex (RN-07) en lugar de recalcular con la receta actual del producto: si la receta
     * cambió después de la venta, la devolución sigue siendo la cantidad que realmente se consumió.
     *
     * @param ventaId venta cuyos movimientos de salida se van a devolver
     * @param motivo  texto que queda en el kardex de cada insumo
     */
    void revertirVenta(Long ventaId, String motivo);
}
