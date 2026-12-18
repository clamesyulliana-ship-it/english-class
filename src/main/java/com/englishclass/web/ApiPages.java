package com.englishclass.web;

import com.englishclass.shared.error.ApiExceptions;

final class ApiPages {

    private ApiPages() {
    }

    static int page(int page) {
        if (page < 0) {
            throw ApiExceptions.bad("INVALID_PAGE", "La página empieza en 0.");
        }
        return page;
    }

    static int size(int size) {
        if (size < 1 || size > 100) {
            throw ApiExceptions.bad("INVALID_PAGE", "El tamaño de página debe estar entre 1 y 100.");
        }
        return size;
    }
}
