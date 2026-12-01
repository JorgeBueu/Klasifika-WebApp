package com.klasifika.controller;

import com.klasifika.config.OrigenPeticion;
import com.klasifika.dto.CodigoRequest;
import com.klasifika.dto.EntradaDto;
import com.klasifika.dto.EquipoPublicoDto;
import com.klasifika.dto.PinNovoRequest;
import com.klasifika.dto.UnirseRequest;
import com.klasifika.dto.XaEstouRequest;
import com.klasifika.service.EntradaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrada con el código de equipo: pública, sin credencial. Todo es POST con el código y los PIN
 * en el cuerpo, nunca en la URL (RF27). Cada operación recibe el origen de la petición para el
 * límite de códigos fallidos (RF39).
 */
@RestController
@RequestMapping("/api/entrada")
public class EntradaController {

    private final EntradaService entrada;

    public EntradaController(EntradaService entrada) {
        this.entrada = entrada;
    }

    /** POST y no GET porque un código fallido cambia algo en el servidor: suma en el límite. */
    @PostMapping("/consulta")
    public EquipoPublicoDto consultar(@RequestBody CodigoRequest req, HttpServletRequest peticion) {
        return entrada.consultar(req, OrigenPeticion.clave(peticion));
    }

    @PostMapping("/unirse")
    @ResponseStatus(HttpStatus.CREATED)
    public EntradaDto unirse(@RequestBody UnirseRequest req, HttpServletRequest peticion) {
        return entrada.unirse(req, OrigenPeticion.clave(peticion));
    }

    /** "Xa estou no equipo": el participante elige su nombre de la lista (por id) y escribe su PIN. */
    @PostMapping("/xa-estou")
    public EntradaDto xaEstou(@RequestBody XaEstouRequest req, HttpServletRequest peticion) {
        return entrada.xaEstou(req, OrigenPeticion.clave(peticion));
    }

    /** Paso 2 de un PIN temporal: el temporal y el PIN nuevo que elige el participante. */
    @PostMapping("/pin-novo")
    public EntradaDto pinNovo(@RequestBody PinNovoRequest req, HttpServletRequest peticion) {
        return entrada.elegirPinNovo(req, OrigenPeticion.clave(peticion));
    }
}
