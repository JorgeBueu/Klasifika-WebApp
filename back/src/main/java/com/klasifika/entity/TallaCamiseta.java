package com.klasifika.entity;

import java.util.Optional;

/** Tallas de camiseta admitidas (RF17). La talla es siempre opcional. */
public enum TallaCamiseta {
    XS, S, M, L, XL, XXL;

    /** Comparación exacta con el nombre: "m" o " M" no valen. */
    public static Optional<TallaCamiseta> desde(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        for (TallaCamiseta t : values()) {
            if (t.name().equals(texto)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
