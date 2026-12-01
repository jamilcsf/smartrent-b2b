package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.dto.MercadoDtos;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.service.MercadoService;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mercado de Canasvieiras e previsao de preco. So gestor e admin (SecurityConfig: {@code /api/gestor/**}): os
 * numeros vem de um estudo de terceiros liberado mediante cadastro e nao sao republicados abertamente.
 */
@RestController
@RequestMapping("/api/gestor/mercado")
public class MercadoController {

    private final MercadoService service;

    public MercadoController(MercadoService service) {
        this.service = service;
    }

    @GetMapping
    public MercadoDtos.Painel painel(@AuthenticationPrincipal Usuario gestor) {
        return service.painel(gestor);
    }

    @GetMapping("/previsao")
    public MercadoDtos.Previsao previsao(@AuthenticationPrincipal Usuario gestor,
                                         @RequestParam Long imovelId,
                                         @RequestParam(defaultValue = "MERCADO") Estrategia estrategia) {
        return service.previsao(gestor, imovelId, estrategia);
    }
}
