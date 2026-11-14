package com.mitocode.system.trackerservice.domain.model;

import java.util.List;

/**
 * Página de resultados de dominio. La devuelven los puertos de consulta para que
 * la aritmética de páginas no quede repartida entre el caso de uso y el recurso.
 *
 * @param content       elementos de la página
 * @param page          número de página devuelto (1-based)
 * @param size          tamaño de página solicitado
 * @param totalElements número total de elementos que cumplen el filtro
 * @param <T>           tipo de cada elemento
 */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {

    /**
     * @return el número total de páginas, o {@code 0} si no hay elementos
     */
    public int totalPages() {
        if (size <= 0 || totalElements <= 0) {
            return 0;
        }
        return (int) Math.ceil((double) totalElements / size);
    }
}
