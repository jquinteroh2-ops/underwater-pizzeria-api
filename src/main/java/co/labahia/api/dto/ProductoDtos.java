package co.labahia.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/** DTO de productos y recetas. */
public final class ProductoDtos {

    private ProductoDtos() {
    }

    public record LineaRecetaRequest(
            @Schema(example = "1") @NotNull Long insumoId,
            @Schema(example = "150") @NotNull @Positive BigDecimal cantidadPorUnidad) {
    }

    public record CrearProductoRequest(
            @Schema(example = "Pizza Hawaiana mediana") @NotBlank @Size(max = 80) String nombre,
            @Schema(example = "Pizzas") @NotBlank @Size(max = 40) String categoria,
            @Schema(example = "32000") @NotNull @Positive BigDecimal precio,
            @NotEmpty(message = "la receta debe tener al menos un insumo") List<@Valid LineaRecetaRequest> receta) {
    }

    public record ActualizarProductoRequest(
            @Schema(example = "Pizza Hawaiana mediana") @NotBlank @Size(max = 80) String nombre,
            @Schema(example = "Pizzas") @NotBlank @Size(max = 40) String categoria,
            @Schema(example = "32000") @NotNull @Positive BigDecimal precio,
            @Schema(description = "Receta completa; reemplaza la anterior")
            @NotEmpty List<@Valid LineaRecetaRequest> receta) {
    }

    public record LineaRecetaResponse(
            @Schema(example = "1") Long insumoId,
            @Schema(example = "Harina de trigo") String insumo,
            @Schema(example = "GRAMO") String unidad,
            @Schema(example = "250") BigDecimal cantidadPorUnidad) {
    }

    public record ProductoResponse(
            @Schema(example = "1") Long id,
            @Schema(example = "Pizza Hawaiana mediana") String nombre,
            @Schema(example = "Pizzas") String categoria,
            @Schema(example = "32000") BigDecimal precio,
            @Schema(example = "true") boolean activo,
            @Schema(description = "Insumos y cantidades que consume una unidad")
            List<LineaRecetaResponse> receta) {
    }

    /** Cuántas unidades de un producto se pueden preparar con el inventario actual. */
    public record DisponibilidadResponse(
            @Schema(example = "1") Long productoId,
            @Schema(example = "Pizza Hawaiana mediana") String producto,
            @Schema(example = "4") long unidadesPosibles,
            @Schema(example = "Queso mozzarella") String insumoLimitante) {
    }
}
