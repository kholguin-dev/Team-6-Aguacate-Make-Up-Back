
package com.aguacatemakeup.backend.service;

import com.aguacatemakeup.backend.dto.CrearProductoDTO;
import com.aguacatemakeup.backend.entity.ImagenProducto;
import com.aguacatemakeup.backend.entity.Producto;
import com.aguacatemakeup.backend.entity.Subcategoria;
import com.aguacatemakeup.backend.entity.EstadoProducto;
import com.aguacatemakeup.backend.repository.ImagenProductoRepository;
import com.aguacatemakeup.backend.repository.ProductoRepository;
import com.aguacatemakeup.backend.repository.SubcategoriaRepository;
import com.aguacatemakeup.backend.repository.DetalleCarritoRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final SubcategoriaRepository subcategoriaRepository;
    private final DetalleCarritoRepository detalleCarritoRepository;
    private final ImagenProductoRepository imagenProductoRepository;

    public ProductoService(
            ProductoRepository productoRepository,
            SubcategoriaRepository subcategoriaRepository,
            DetalleCarritoRepository detalleCarritoRepository,
            ImagenProductoRepository imagenProductoRepository) {

        this.productoRepository = productoRepository;
        this.subcategoriaRepository = subcategoriaRepository;
        this.detalleCarritoRepository = detalleCarritoRepository;
        this.imagenProductoRepository = imagenProductoRepository;
    }

    // 1. Obtener todos los productos
    public List<Producto> obtenerTodosLosProductos() {
        return productoRepository.findAll();
    }

    // 2. Obtener un producto por su ID
    public Producto obtenerProductoPorId(Long idProducto) {
        return productoRepository.findById(idProducto)
                .orElseThrow(() ->
                        new RuntimeException("Producto no encontrado"));
    }

    // 3. Obtener únicamente productos publicados
    public List<Producto> obtenerProductosPublicados() {
        return productoRepository.findByEstadoAndActivoTrue(
                EstadoProducto.Publicado);
    }

    // 4. Obtener productos por subcategoría
    public List<Producto> obtenerProductosPorSubcategoria(
            Long idSubcategoria) {

        return productoRepository
                .findBySubcategoria_IdSubcategoria(idSubcategoria);
    }

    // 5. Registrar un producto
    @Transactional
    public Producto guardarProducto(CrearProductoDTO productoDTO) {

        // Convertir el DTO en una entidad Producto.
        Producto producto = convertirDTOaProducto(productoDTO);

        validarProducto(producto);

        if (productoRepository.existsByCodigoProducto(
                producto.getCodigoProducto())) {

            throw new RuntimeException(
                    "El código del producto ya está registrado");
        }

        if (productoRepository.existsBySku(producto.getSku())) {

            throw new RuntimeException(
                    "El SKU ya está registrado");
        }

        if (producto.getEstado() == null) {
            producto.setEstado(EstadoProducto.Borrador);
        }

        if (producto.getActivo() == null) {
            producto.setActivo(true);
        }

        Producto productoGuardado = productoRepository.save(producto);

        // Guardar la imagen principal enviada junto con el producto.
        guardarImagenPrincipal(productoGuardado, productoDTO);

        return productoGuardado;
    }

    // Registrar la imagen principal del producto recién creado.
    private void guardarImagenPrincipal(
            Producto producto, CrearProductoDTO productoDTO) {

        String url = productoDTO.getImagen();

        // Sin imagen, o con la imagen por defecto del front (logo): no se guarda.
        if (url == null || url.isBlank()
                || url.contains("logo.png")) {
            return;
        }

        url = url.trim();

        if (url.length() > ImagenProductoService.LIMITE_URL_IMAGEN) {
            throw new RuntimeException("La imagen es demasiado grande");
        }

        String textoAlternativo =
                productoDTO.getTextoAlternativo() != null
                        && !productoDTO.getTextoAlternativo().isBlank()
                        ? productoDTO.getTextoAlternativo().trim()
                        : producto.getNombre();

        ImagenProducto imagen = new ImagenProducto();
        imagen.setProducto(producto);
        imagen.setUrl(url);
        imagen.setTextoAlternativo(textoAlternativo);
        imagen.setEsPrincipal(true);
        imagen.setOrden(1);

        imagenProductoRepository.save(imagen);
    }

    // Convertir los datos del DTO en una entidad Producto.
    private Producto convertirDTOaProducto(CrearProductoDTO productoDTO) {

        Producto producto = new Producto();

        // Identificación del producto.
        producto.setCodigoProducto(productoDTO.getId());
        producto.setSku(productoDTO.getSku());

        // Información descriptiva.
        producto.setNombre(productoDTO.getNombre());
        producto.setMarca(productoDTO.getMarca());
        producto.setDescripcion(productoDTO.getDescripcion());

        // Buscar la subcategoría correspondiente en la base de datos.
        Subcategoria subcategoria =
                subcategoriaRepository
                        .findByNombreAndCategoria_Nombre(
                                productoDTO.getSubcategoria(),
                                productoDTO.getCategoria())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La subcategoría indicada no existe"));

        producto.setSubcategoria(subcategoria);

        // Precios.
        producto.setPrecioBase(
                productoDTO.getPrecio() != null
                        ? BigDecimal.valueOf(productoDTO.getPrecio())
                        : null
        );

        producto.setPrecioPromocional(
                productoDTO.getPreciopromocional() != null
                        ? BigDecimal.valueOf(
                        productoDTO.getPreciopromocional())
                        : null
        );

        // Stock y tamaño.
        producto.setStock(productoDTO.getStock());
        producto.setTamano(productoDTO.getTamano());

        // Estado del producto.
        producto.setEstado(
                productoDTO.getEstado() != null
                        ? EstadoProducto.valueOf(
                        productoDTO.getEstado())
                        : EstadoProducto.Borrador
        );

        // Indicadores del producto.
        producto.setDestacado(
                productoDTO.getDestacado() != null
                        ? productoDTO.getDestacado()
                        : false
        );

        producto.setNovedades(
                productoDTO.getNovedades() != null
                        ? productoDTO.getNovedades()
                        : false
        );

        producto.setActivo(true);

        return producto;
    }

    // 6. Actualizar un producto
    @Transactional
    public Producto actualizarProducto(
            Long idProducto, Producto datosActualizados) {

        Producto productoExistente =
                obtenerProductoPorId(idProducto);

        validarProducto(datosActualizados);

        if (productoRepository
                .existsByCodigoProductoAndIdProductoNot(
                        datosActualizados.getCodigoProducto(),
                        idProducto)) {

            throw new RuntimeException(
                    "El código del producto ya está registrado");
        }

        if (productoRepository
                .existsBySkuAndIdProductoNot(
                        datosActualizados.getSku(),
                        idProducto)) {

            throw new RuntimeException(
                    "El SKU ya está registrado");
        }

        productoExistente.setCodigoProducto(
                datosActualizados.getCodigoProducto());

        productoExistente.setSku(datosActualizados.getSku());
        productoExistente.setSubcategoria(
                datosActualizados.getSubcategoria());
        productoExistente.setNombre(datosActualizados.getNombre());
        productoExistente.setMarca(datosActualizados.getMarca());
        productoExistente.setDescripcion(
                datosActualizados.getDescripcion());
        productoExistente.setPrecioBase(
                datosActualizados.getPrecioBase());
        productoExistente.setPrecioPromocional(
                datosActualizados.getPrecioPromocional());
        productoExistente.setStock(datosActualizados.getStock());
        productoExistente.setTamano(datosActualizados.getTamano());
        productoExistente.setEstado(datosActualizados.getEstado());
        productoExistente.setDestacado(datosActualizados.getDestacado());
        productoExistente.setNovedades(datosActualizados.getNovedades());
        productoExistente.setActivo(datosActualizados.getActivo());

        return productoRepository.save(productoExistente);
    }

    // 7. Eliminar un producto
    @Transactional

// Eliminación lógica de un producto
    public void eliminarProducto(Long id) {

        // Buscar el producto por su ID
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "No se encontró el producto con ID: " + id
                ));

        // Desactivar el producto, no eliminarlo físicamente
        producto.setActivo(false);

        // Guardar los cambios en la base de datos
        productoRepository.save(producto);
    }

    // Validaciones del producto
    private void validarProducto(Producto producto) {

        if (producto.getSubcategoria() == null
                || producto.getSubcategoria().getIdSubcategoria() == null) {

            throw new RuntimeException(
                    "El producto debe tener una subcategoría");
        }

        Long idSubcategoria =
                producto.getSubcategoria().getIdSubcategoria();

        Subcategoria subcategoria =
                subcategoriaRepository.findById(idSubcategoria)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "La subcategoría no existe"));

        producto.setSubcategoria(subcategoria);

        if (producto.getStock() == null
                || producto.getStock() < 0) {

            throw new RuntimeException(
                    "El stock no puede ser negativo ni nulo");
        }

        if (producto.getPrecioBase() == null
                || producto.getPrecioBase().signum() < 0) {

            throw new RuntimeException(
                    "El precio base debe ser mayor o igual a cero");
        }

        if (producto.getPrecioPromocional() != null
                && (producto.getPrecioPromocional().signum() < 0
                || producto.getPrecioPromocional()
                .compareTo(producto.getPrecioBase()) > 0)) {

            throw new RuntimeException(
                    "El precio promocional no puede ser negativo ni superar el precio base");
        }
    }
}
