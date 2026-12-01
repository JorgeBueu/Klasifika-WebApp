package com.klasifika.config;

import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;

/**
 * "Origen" de una petición para el límite de códigos fallidos (RF39, D9): su IP. En IPv6 se
 * agrupa por el prefijo /64 (los 8 primeros bytes), porque un móvil recibe un /64 entero y podría
 * ir cambiando de dirección dentro de él.
 * Detrás de Nginx, getRemoteAddr() ya trae la IP real gracias a server.forward-headers-strategy.
 */
public final class OrigenPeticion {

    private OrigenPeticion() {
    }

    public static String clave(HttpServletRequest peticion) {
        String ip = peticion.getRemoteAddr();
        if (ip == null || !ip.contains(":")) {
            return ip;   // IPv4 tal cual
        }
        try {
            // Es un literal IPv6: no hace ninguna consulta de DNS
            InetAddress direccion = InetAddress.getByName(ip);
            if (direccion instanceof Inet4Address v4) {
                return v4.getHostAddress();   // ::ffff:192.168.1.20 es una IPv4 disfrazada
            }
            if (direccion instanceof Inet6Address v6) {
                byte[] prefijo = new byte[8];
                System.arraycopy(v6.getAddress(), 0, prefijo, 0, 8);
                return "v6:" + HexFormat.of().formatHex(prefijo);
            }
        } catch (UnknownHostException e) {
            // no es una IP válida: se usa el texto tal cual
        }
        return ip;
    }
}
