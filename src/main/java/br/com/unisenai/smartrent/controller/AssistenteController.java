package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.dto.AssistenteDtos;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.service.assistente.AssistenteMercadoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assistente de mercado. So gestor e admin ({@code /api/gestor/**}). Nao recebe id de usuario nem de conversa:
 * tudo e sempre do proprio autenticado.
 */
@RestController
@RequestMapping("/api/gestor/assistente")
public class AssistenteController {

    private final AssistenteMercadoService service;

    public AssistenteController(AssistenteMercadoService service) {
        this.service = service;
    }

    @GetMapping
    public AssistenteDtos.Conversa conversa(@AuthenticationPrincipal Usuario gestor) {
        return service.conversa(gestor);
    }

    @PostMapping("/perguntas")
    public AssistenteDtos.Troca perguntar(@AuthenticationPrincipal Usuario gestor,
                                          @RequestBody AssistenteDtos.Pergunta pergunta) {
        return service.perguntar(gestor, pergunta.texto());
    }

    @DeleteMapping
    public ResponseEntity<Void> limpar(@AuthenticationPrincipal Usuario gestor) {
        service.limpar(gestor);
        return ResponseEntity.noContent().build();
    }
}
