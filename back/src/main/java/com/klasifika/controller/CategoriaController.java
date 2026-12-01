package com.klasifika.controller;

import com.klasifika.config.UsuarioToken;
import com.klasifika.dto.CategoriaDto;
import com.klasifika.dto.CategoriaRequest;
import com.klasifika.service.CategoriaService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/competiciones/{id}/categorias")
public class CategoriaController {

    private final CategoriaService categorias;

    public CategoriaController(CategoriaService categorias) {
        this.categorias = categorias;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoriaDto crear(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                              @RequestBody CategoriaRequest req) {
        return categorias.crear(UsuarioToken.organizacionId(jwt), id, req);
    }

    @PutMapping("/{categoriaId}")
    public CategoriaDto renombrar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @PathVariable Long categoriaId, @RequestBody CategoriaRequest req) {
        return categorias.renombrar(UsuarioToken.organizacionId(jwt), id, categoriaId, req);
    }

    @DeleteMapping("/{categoriaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                         @PathVariable Long categoriaId) {
        categorias.eliminar(UsuarioToken.organizacionId(jwt), id, categoriaId);
    }
}
