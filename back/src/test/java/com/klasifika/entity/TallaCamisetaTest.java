package com.klasifika.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** RF17: la talla se compara de forma exacta. */
class TallaCamisetaTest {

    @Test
    void lasSeisTallasValen() {
        assertThat(TallaCamiseta.desde("XS")).contains(TallaCamiseta.XS);
        assertThat(TallaCamiseta.desde("M")).contains(TallaCamiseta.M);
        assertThat(TallaCamiseta.desde("XXL")).contains(TallaCamiseta.XXL);
    }

    @Test
    void minusculasEspaciosYTallasInventadasNoValen() {
        assertThat(TallaCamiseta.desde("m")).isEmpty();
        assertThat(TallaCamiseta.desde(" M")).isEmpty();
        assertThat(TallaCamiseta.desde("XXXL")).isEmpty();
        assertThat(TallaCamiseta.desde("")).isEmpty();
        assertThat(TallaCamiseta.desde(null)).isEmpty();
    }
}
