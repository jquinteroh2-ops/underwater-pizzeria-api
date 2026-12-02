package co.labahia.api.service;

import co.labahia.api.dto.ProductoDtos.ActualizarProductoRequest;
import co.labahia.api.dto.ProductoDtos.CrearProductoRequest;
import co.labahia.api.dto.ProductoDtos.DisponibilidadResponse;
import co.labahia.api.dto.ProductoDtos.ProductoResponse;
import java.util.List;

/** Gestión de productos del menú y de sus recetas. */
public interface ProductoService {

    /** Crea un producto y define su receta; el nombre debe ser único (RN-06). */
    ProductoResponse crear(CrearProductoRequest request);

    /** Lista los productos activos ordenados por nombre. */
    List<ProductoResponse> listar();

    /** Consulta un producto por su identificador. */
    ProductoResponse obtener(Long id);

    /** Actualiza los datos del producto y reemplaza por completo su receta. */
    ProductoResponse actualizar(Long id, ActualizarProductoRequest request);

    /** Borrado lógico: el producto deja de listarse, pero conserva su historial de ventas. */
    void desactivar(Long id);

    /** RN-09: unidades que se pueden preparar con el inventario actual y el insumo que limita. */
    DisponibilidadResponse disponibilidad(Long id);
}
