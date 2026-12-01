package com.klasifika.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** D9: el origen es la IP; en IPv6, el prefijo /64. */
class OrigenPeticionTest {

    private static String clave(String ip) {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        peticion.setRemoteAddr(ip);
        return OrigenPeticion.clave(peticion);
    }

    @Test
    void ipv4SeUsaTalCual() {
        assertThat(clave("192.168.1.20")).isEqualTo("192.168.1.20");
    }

    @Test
    void dosIpv6DelMismoPrefijo64DanLaMismaClave() {
        assertThat(clave("2a02:8071:1234:5678:aaaa:bbbb:cccc:dddd"))
                .isEqualTo(clave("2a02:8071:1234:5678:1:2:3:4"))
                .startsWith("v6:");
    }

    @Test
    void ipv6DePrefijosDistintosDanClavesDistintas() {
        assertThat(clave("2a02:8071:1234:5678::1")).isNotEqualTo(clave("2a02:8071:1234:5679::1"));
    }

    @Test
    void unaIpv4EnFormatoIpv6SeTrataComoIpv4() {
        assertThat(clave("::ffff:192.168.1.20")).isEqualTo("192.168.1.20");
    }
}
