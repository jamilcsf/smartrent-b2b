package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.dto.BugDtos.BugCriado;
import br.com.unisenai.smartrent.dto.BugDtos.NovoBugRequest;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.service.BugService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Envio de relato de problema (ADR-011). Publico de proposito: quem encontra um bug muitas vezes nem consegue entrar.
 * O token, quando existe, so identifica quem relatou; o papel nunca vem do corpo. Limitado por IP e por conta.
 */
@RestController
@RequestMapping("/api/bugs")
public class BugController {

    private final BugService service;

    public BugController(BugService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<BugCriado> relatar(@RequestBody NovoBugRequest corpo,
                                             @AuthenticationPrincipal Usuario usuario,
                                             HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.registrar(corpo, usuario, http.getRemoteAddr(), http.getHeader("User-Agent")));
    }
}
