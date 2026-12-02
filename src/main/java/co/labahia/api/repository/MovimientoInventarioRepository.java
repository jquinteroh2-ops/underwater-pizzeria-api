package co.labahia.api.repository;

import co.labahia.api.domain.model.MovimientoInventario;
import co.labahia.api.domain.model.TipoMovimiento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {

    List<MovimientoInventario> findByInsumoIdOrderByFechaDescIdDesc(Long insumoId);

    /** Movimientos de una venta, en orden de registro, para poder revertirlos exactamente. */
    List<MovimientoInventario> findByVentaIdAndTipoOrderByIdAsc(Long ventaId, TipoMovimiento tipo);
}
