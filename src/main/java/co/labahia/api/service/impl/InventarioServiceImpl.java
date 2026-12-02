package co.labahia.api.service.impl;

import co.labahia.api.domain.exception.RecursoNoEncontradoException;
import co.labahia.api.domain.exception.ReglaNegocioException;
import co.labahia.api.domain.model.TipoMovimiento;
import co.labahia.api.domain.model.Insumo;
import co.labahia.api.domain.model.MovimientoInventario;
import co.labahia.api.dto.InsumoDtos.AjusteInventarioRequest;
import co.labahia.api.dto.InsumoDtos.EntradaInventarioRequest;
import co.labahia.api.dto.InsumoDtos.InsumoResponse;
import co.labahia.api.dto.InsumoDtos.MovimientoResponse;
import co.labahia.api.mapper.InsumoMapper;
import co.labahia.api.repository.InsumoRepository;
import co.labahia.api.repository.MovimientoInventarioRepository;
import co.labahia.api.service.InventarioService;
import co.labahia.api.service.MovimientoStockService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InventarioServiceImpl implements InventarioService, MovimientoStockService {

    private final InsumoRepository insumos;
    private final MovimientoInventarioRepository movimientos;

    public InventarioServiceImpl(InsumoRepository insumos, MovimientoInventarioRepository movimientos) {
        this.insumos = insumos;
        this.movimientos = movimientos;
    }

    @Override
    public InsumoResponse registrarEntrada(Long insumoId, EntradaInventarioRequest request) {
        Insumo insumo = bloquear(insumoId);
        insumo.ingresar(request.cantidad());
        movimientos.save(new MovimientoInventario(insumo, TipoMovimiento.ENTRADA, request.cantidad(), request.motivo(), null));
        return InsumoMapper.toResponse(insumo);
    }

    @Override
    public InsumoResponse ajustarPorConteo(Long insumoId, AjusteInventarioRequest request) {
        Insumo insumo = bloquear(insumoId);
        BigDecimal diferencia = request.cantidadContada().subtract(insumo.getCantidadActual());
        insumo.ajustarA(request.cantidadContada());
        movimientos.save(new MovimientoInventario(insumo, TipoMovimiento.AJUSTE, diferencia, request.motivo(), null));
        return InsumoMapper.toResponse(insumo);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MovimientoResponse> kardex(Long insumoId) {
        if (!insumos.existsById(insumoId)) {
            throw new RecursoNoEncontradoException("Insumo", insumoId);
        }
        return movimientos.findByInsumoIdOrderByFechaDescIdDesc(insumoId).stream().map(InsumoMapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InsumoResponse> alertasStockBajo() {
        return insumos.findEnAlerta().stream().map(InsumoMapper::toResponse).toList();
    }

    /** Contrato con ventas: cantidad positiva entra al inventario, negativa sale (RN-01, RN-07). */
    @Override
    public void aplicarMovimiento(Insumo insumo, TipoMovimiento tipo, BigDecimal cantidad, String motivo, Long ventaId) {
        if (cantidad.signum() < 0) {
            insumo.descontar(cantidad.negate());   // lanza StockInsuficienteException si no alcanza
        } else {
            insumo.ingresar(cantidad);
        }
        movimientos.save(new MovimientoInventario(insumo, tipo, cantidad, motivo, ventaId));
    }

    /** Revierte el kardex de la venta: lo que salió en la VENTA vuelve con un movimiento de ANULACION. */
    @Override
    public void revertirVenta(Long ventaId, String motivo) {
        List<MovimientoInventario> salidas = movimientos.findByVentaIdAndTipoOrderByIdAsc(ventaId, TipoMovimiento.VENTA);
        if (salidas.isEmpty()) {
            throw new ReglaNegocioException("No hay movimientos de inventario para la venta #" + ventaId + ".");
        }

        // Agrupa por insumo y ordena por id para bloquear siempre en el mismo orden (evita interbloqueos).
        Map<Long, BigDecimal> devolver = new TreeMap<>();
        for (MovimientoInventario salida : salidas) {
            devolver.merge(salida.getInsumo().getId(), salida.getCantidad().negate(), BigDecimal::add);
        }
        devolver.forEach((insumoId, cantidad) -> {
            Insumo insumo = bloquear(insumoId);
            aplicarMovimiento(insumo, TipoMovimiento.ANULACION, cantidad, motivo, ventaId);
        });
    }

    private Insumo bloquear(Long id) {
        return insumos.findByIdParaActualizar(id).orElseThrow(() -> new RecursoNoEncontradoException("Insumo", id));
    }
}
