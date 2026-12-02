package co.labahia.api.service.impl;

import co.labahia.api.domain.exception.RecursoNoEncontradoException;
import co.labahia.api.domain.exception.ReglaNegocioException;
import co.labahia.api.domain.exception.StockInsuficienteException;
import co.labahia.api.domain.model.DetalleVenta;
import co.labahia.api.domain.model.EstadoVenta;
import co.labahia.api.domain.model.TipoMovimiento;
import co.labahia.api.domain.model.Insumo;
import co.labahia.api.domain.model.LineaReceta;
import co.labahia.api.domain.model.Producto;
import co.labahia.api.domain.model.Venta;
import co.labahia.api.dto.VentaDtos.*;
import co.labahia.api.mapper.VentaMapper;
import co.labahia.api.repository.InsumoRepository;
import co.labahia.api.repository.ProductoRepository;
import co.labahia.api.repository.VentaRepository;
import co.labahia.api.service.MovimientoStockService;
import co.labahia.api.service.VentaService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class VentaServiceImpl implements VentaService {

    static final ZoneId ZONA = ZoneId.of("America/Bogota");

    private final VentaRepository ventas;
    private final ProductoRepository productos;
    private final InsumoRepository insumos;
    private final MovimientoStockService inventario;

    public VentaServiceImpl(VentaRepository ventas, ProductoRepository productos, InsumoRepository insumos,
                            MovimientoStockService inventario) {
        this.ventas = ventas;
        this.productos = productos;
        this.insumos = insumos;
        this.inventario = inventario;
    }

    /**
     * RN-02: la venta descuenta los insumos según la receta, TODO en una sola transacción.
     * Primero calcula el consumo total y verifica que alcance; si un insumo no alcanza, no se registra nada.
     */
    @Override
    public VentaResponse registrar(RegistrarVentaRequest request) {
        Venta venta = new Venta(request.cajero());
        Map<Long, BigDecimal> consumo = new LinkedHashMap<>();

        for (ItemVentaRequest item : agrupar(request.items())) {
            Producto producto = productos.findById(item.productoId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto", item.productoId()));
            producto.verificarVendible();                                       // RN-05
            venta.agregarDetalle(producto, item.cantidad());
            for (LineaReceta linea : producto.getReceta()) {
                BigDecimal total = linea.getCantidadPorUnidad().multiply(BigDecimal.valueOf(item.cantidad()));
                consumo.merge(linea.getInsumo().getId(), total, BigDecimal::add);
            }
        }

        // Bloquea los insumos en orden de id (evita interbloqueos) y valida TODO antes de descontar
        List<Insumo> bloqueados = new ArrayList<>();
        List<String> faltantes = new ArrayList<>();
        for (Long insumoId : new TreeSet<>(consumo.keySet())) {
            Insumo insumo = insumos.findByIdParaActualizar(insumoId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Insumo", insumoId));
            if (!insumo.alcanzaPara(consumo.get(insumoId))) {
                faltantes.add(insumo.getNombre() + " (hay " + insumo.getCantidadActual().stripTrailingZeros().toPlainString()
                        + ", se necesitan " + consumo.get(insumoId).stripTrailingZeros().toPlainString() + ")");
            }
            bloqueados.add(insumo);
        }
        if (!faltantes.isEmpty()) {
            throw new StockInsuficienteException("No hay inventario suficiente: " + String.join("; ", faltantes) + ".");
        }

        ventas.save(venta);
        for (Insumo insumo : bloqueados) {
            inventario.aplicarMovimiento(insumo, TipoMovimiento.VENTA, consumo.get(insumo.getId()).negate(),
                    "Venta #" + venta.getId(), venta.getId());
        }
        return VentaMapper.toResponse(venta);
    }

    @Override
    @Transactional(readOnly = true)
    public VentaResponse obtener(Long id) {
        return VentaMapper.toResponse(buscar(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VentaResponse> listarDelDia(LocalDate fecha) {
        return ventas.findByFechaBetweenOrderByFechaDesc(inicio(fecha), fin(fecha)).stream()
                .map(VentaMapper::toResponse).toList();
    }

    /**
     * RN-03: anular devuelve al inventario exactamente lo que la venta consumió.
     * Se revierte el kardex de la venta, no la receta actual del producto: si la receta cambió
     * después de vender, la devolución sigue siendo la cantidad real que salió del inventario.
     */
    @Override
    public VentaResponse anular(Long id, AnularVentaRequest request) {
        Venta venta = buscar(id);
        venta.anular(request.motivo());
        inventario.revertirVenta(venta.getId(),
                "Anulación de la venta #" + venta.getId() + ": " + request.motivo().trim());
        return VentaMapper.toResponse(venta);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenDiaResponse resumenDelDia(LocalDate fecha) {
        List<Venta> delDia = ventas.findByFechaBetweenOrderByFechaDesc(inicio(fecha), fin(fecha));
        List<Venta> confirmadas = delDia.stream().filter(v -> v.getEstado() == EstadoVenta.CONFIRMADA).toList();
        Map<String, long[]> unidades = new TreeMap<>();
        Map<String, BigDecimal> totales = new TreeMap<>();
        for (Venta v : confirmadas) {
            for (DetalleVenta d : v.getDetalles()) {
                unidades.computeIfAbsent(d.getNombreProducto(), k -> new long[1])[0] += d.getCantidad();
                totales.merge(d.getNombreProducto(), d.getSubtotal(), BigDecimal::add);
            }
        }
        List<ProductoVendido> productosVendidos = unidades.entrySet().stream()
                .map(e -> new ProductoVendido(e.getKey(), e.getValue()[0], totales.get(e.getKey())))
                .sorted(Comparator.comparingLong(ProductoVendido::unidades).reversed())
                .toList();
        BigDecimal total = confirmadas.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ResumenDiaResponse(fecha, confirmadas.size(), delDia.size() - confirmadas.size(), total, productosVendidos);
    }

    /** Si el mismo producto viene dos veces en la petición, se suma en una sola línea. */
    private static Collection<ItemVentaRequest> agrupar(List<ItemVentaRequest> items) {
        Map<Long, Integer> porProducto = new LinkedHashMap<>();
        items.forEach(i -> porProducto.merge(i.productoId(), i.cantidad(), Integer::sum));
        if (porProducto.values().stream().anyMatch(c -> c > 200)) {
            throw new ReglaNegocioException("No se pueden vender más de 200 unidades de un producto en una venta.");
        }
        return porProducto.entrySet().stream().map(e -> new ItemVentaRequest(e.getKey(), e.getValue())).toList();
    }

    private Venta buscar(Long id) {
        return ventas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Venta", id));
    }

    private static OffsetDateTime inicio(LocalDate fecha) {
        return fecha.atStartOfDay(ZONA).toOffsetDateTime();
    }

    private static OffsetDateTime fin(LocalDate fecha) {
        return fecha.plusDays(1).atStartOfDay(ZONA).toOffsetDateTime().minusNanos(1);
    }
}
