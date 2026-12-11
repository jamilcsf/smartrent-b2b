package br.com.unisenai.smartrent.controller;

import br.com.unisenai.smartrent.dto.AdminDtos.Pagina;
import br.com.unisenai.smartrent.dto.BugDtos.BugAdmin;
import br.com.unisenai.smartrent.dto.BugDtos.ResumoBugs;
import br.com.unisenai.smartrent.dto.BugDtos.TratarBugRequest;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.service.BugService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** Triagem dos relatos de problema no painel de admin: tudo sob /api/admin/**, que o SecurityConfig restringe ao ADMIN. */
@RestController
@RequestMapping("/api/admin/bugs")
public class BugAdminController {

    private final BugService service;

    public BugAdminController(BugService service) {
        this.service = service;
    }

    @GetMapping
    public Pagina<BugAdmin> listar(@RequestParam(required = false) String busca,
                                   @RequestParam(required = false) String status,
                                   @RequestParam(required = false) String categoria,
                                   @RequestParam(required = false) Integer pagina,
                                   @RequestParam(required = false) Integer tamanho) {
        return service.listar(busca, status, categoria, pagina, tamanho);
    }

    @GetMapping("/resumo")
    public ResumoBugs resumo() {
        return service.resumo();
    }

    /** A captura de tela do relato (JPEG recodificado pelo servidor). Privada: so o admin, sem cache compartilhado. */
    @GetMapping("/{id}/captura")
    public ResponseEntity<byte[]> captura(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(service.captura(id));
    }

    @PatchMapping("/{id}")
    public BugAdmin tratar(@PathVariable Long id, @RequestBody TratarBugRequest corpo,
                           @AuthenticationPrincipal Usuario admin) {
        return service.tratar(id, corpo, admin);
    }
}
