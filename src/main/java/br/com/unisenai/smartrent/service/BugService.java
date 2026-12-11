package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.dto.AdminDtos.Pagina;
import br.com.unisenai.smartrent.dto.BugDtos.BugAdmin;
import br.com.unisenai.smartrent.dto.BugDtos.BugCriado;
import br.com.unisenai.smartrent.dto.BugDtos.NovoBugRequest;
import br.com.unisenai.smartrent.dto.BugDtos.ResumoBugs;
import br.com.unisenai.smartrent.dto.BugDtos.TratarBugRequest;
import br.com.unisenai.smartrent.model.RelatorioBug;
import br.com.unisenai.smartrent.model.RelatorioBugCaptura;
import br.com.unisenai.smartrent.model.Usuario;
import br.com.unisenai.smartrent.model.enums.CategoriaBug;
import br.com.unisenai.smartrent.model.enums.Dispositivo;
import br.com.unisenai.smartrent.model.enums.OrigemBug;
import br.com.unisenai.smartrent.model.enums.StatusBug;
import br.com.unisenai.smartrent.repository.RelatorioBugCapturaRepository;
import br.com.unisenai.smartrent.repository.RelatorioBugRepository;
import br.com.unisenai.smartrent.service.erro.LimiteExcedidoException;
import br.com.unisenai.smartrent.service.erro.RecursoNaoEncontradoException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Relatos de problema (ADR-011). O envio e publico (visitante ou logado), entao NADA do que chega e confiado: o texto
 * e limpo e limitado, categoria/origem/pagina sao validadas, o aparelho e deduzido do tamanho da tela e a hora e a do
 * servidor. Quem envia e limitado por IP e, quando logado, por conta, para o formulario nao virar canal de spam.
 * Nao se guarda IP nem conteudo de formularios; o user-agent e truncado.
 */
@Service
public class BugService {

    static final int DESCRICAO_MIN = 10;
    static final int DESCRICAO_MAX = 1000;
    static final int NOTA_MAX = 500;
    static final int TAMANHO_MAX = 50;
    private static final Pattern PAGINA = Pattern.compile("^/[A-Za-z0-9_./{}-]{0,78}$");
    private static final Pattern ID_NUMERICO = Pattern.compile("/imoveis/\\d+");
    private static final Pattern CONTROLE = Pattern.compile("[\\p{Cntrl}&&[^\\n]]");
    private static final Pattern LINHAS_EM_EXCESSO = Pattern.compile("\\n{3,}");

    private final RelatorioBugRepository repository;
    private final RelatorioBugCapturaRepository capturas;
    private final LimitadorDeTaxa limitador;
    private final Clock clock;

    public BugService(RelatorioBugRepository repository, RelatorioBugCapturaRepository capturas,
                      LimitadorDeTaxa limitador, Clock clock) {
        this.repository = repository;
        this.capturas = capturas;
        this.limitador = limitador;
        this.clock = clock;
    }

    /**
     * @param origemIp chave de limite (IP de quem envia); so em memoria, nunca gravada
     * @throws IllegalArgumentException texto fora do tamanho ou categoria invalida (HTTP 400)
     * @throws LimiteExcedidoException  envios demais em pouco tempo (HTTP 429)
     */
    @Transactional
    public BugCriado registrar(NovoBugRequest req, Usuario usuario, String origemIp, String userAgent) {
        if (req == null) {
            throw new IllegalArgumentException("Descreva o problema.");
        }
        String descricao = limparTexto(req.descricao(), DESCRICAO_MAX);
        if (descricao.length() < DESCRICAO_MIN) {
            throw new IllegalArgumentException("Descreva o problema com pelo menos " + DESCRICAO_MIN + " caracteres.");
        }
        CategoriaBug categoria = categoria(req.categoria());
        if (categoria == null) {
            throw new IllegalArgumentException("Escolha o tipo de problema.");
        }
        // O limite so conta pedidos que passaram da validacao de forma (texto e categoria): quem erra o formulario nao
        // gasta a cota, e uma pessoa real (poucos relatos por hora) fica longe do teto.
        if (!limitador.permitir("bug:ip:" + origemIp, 5, Duration.ofMinutes(10))
                || (usuario != null && !limitador.permitir("bug:usuario:" + usuario.getId(), 10, Duration.ofHours(1)))) {
            throw new LimiteExcedidoException("Você enviou vários relatos em pouco tempo. Tente novamente em alguns minutos.");
        }
        OrigemBug origem = "SHAKE".equalsIgnoreCase(req.origem()) ? OrigemBug.SHAKE : OrigemBug.MENU;
        String papel = usuario == null ? "VISITANTE" : usuario.getPapel().name();
        RelatorioBug bug = new RelatorioBug(usuario, papel, categoria, origem, descricao, normalizarPagina(req.pagina()),
                dispositivo(req.largura()), tela(req.largura(), req.altura()), truncar(userAgent, 200), clock.instant());
        Long id = repository.save(bug).getId();
        // A captura e opcional: se vier invalida (tipo, tamanho, pixels), o relato e gravado sem ela.
        CapturaDeTela.Resultado captura = CapturaDeTela.normalizar(req.captura());
        if (captura != null) {
            capturas.save(new RelatorioBugCaptura(id, captura.jpeg(), captura.largura(), captura.altura(), clock.instant()));
        }
        return new BugCriado(id, captura != null);
    }

    // ---------------------------------------------------------------- painel de admin

    @Transactional(readOnly = true)
    public Pagina<BugAdmin> listar(String busca, String status, String categoria, Integer pagina, Integer tamanho) {
        Specification<RelatorioBug> spec = (raiz, q, cb) -> {
            List<Predicate> filtros = new ArrayList<>();
            StatusBug st = status(status);
            if (st != null) {
                filtros.add(cb.equal(raiz.get("status"), st));
            }
            CategoriaBug cat = categoria(categoria);
            if (cat != null) {
                filtros.add(cb.equal(raiz.get("categoria"), cat));
            }
            if (busca != null && !busca.isBlank()) {
                String padrao = "%" + busca.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%")
                        .replace("_", "\\_") + "%";
                filtros.add(cb.or(cb.like(cb.lower(raiz.get("descricao")), padrao, '\\'),
                        cb.like(cb.lower(raiz.get("pagina")), padrao, '\\')));
            }
            return cb.and(filtros.toArray(new Predicate[0]));
        };
        int p = pagina == null ? 0 : Math.max(0, pagina);
        int t = tamanho == null ? 15 : Math.max(1, Math.min(tamanho, TAMANHO_MAX));
        Page<RelatorioBug> r = repository.findAll(spec, PageRequest.of(p, t, Sort.by(Sort.Direction.DESC, "id")));
        List<Long> ids = r.getContent().stream().map(RelatorioBug::getId).toList();
        Set<Long> comCaptura = ids.isEmpty() ? Set.of() : new HashSet<>(capturas.idsComCaptura(ids));
        return new Pagina<>(r.getContent().stream().map(b -> paraAdmin(b, comCaptura.contains(b.getId()))).toList(),
                r.getNumber(), r.getSize(), r.getTotalElements(), r.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ResumoBugs resumo() {
        long novos = repository.countByStatus(StatusBug.NOVO);
        long analise = repository.countByStatus(StatusBug.EM_ANALISE);
        long resolvidos = repository.countByStatus(StatusBug.RESOLVIDO);
        long descartados = repository.countByStatus(StatusBug.DESCARTADO);
        long shake = repository.count((raiz, q, cb) -> cb.equal(raiz.get("origem"), OrigemBug.SHAKE));
        return new ResumoBugs(novos, analise, resolvidos, descartados, novos + analise + resolvidos + descartados, shake);
    }

    @Transactional
    public BugAdmin tratar(Long id, TratarBugRequest req, Usuario admin) {
        RelatorioBug bug = repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Relato não encontrado."));
        StatusBug novo = req == null ? null : status(req.status());
        if (novo == null) {
            throw new IllegalArgumentException("Escolha uma situação válida.");
        }
        String nota = req.nota() == null ? null : limparTexto(req.nota(), NOTA_MAX);
        bug.tratar(novo, nota == null || nota.isEmpty() ? null : nota, admin, clock.instant());
        return paraAdmin(bug, capturas.existsById(id));
    }

    /** Bytes da captura (JPEG) de um relato; so o admin chega aqui (SecurityConfig). */
    @Transactional(readOnly = true)
    public byte[] captura(Long id) {
        return capturas.findById(id).map(RelatorioBugCaptura::getConteudo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Este relato não tem captura de tela."));
    }

    private static BugAdmin paraAdmin(RelatorioBug b, boolean temCaptura) {
        Usuario autor = b.getUsuario();
        return new BugAdmin(b.getId(), b.getCategoria().name(), b.getCategoria().rotulo, b.getOrigem().name(),
                b.getDescricao(), b.getPagina(), b.getDispositivo().name(), b.getTela(), b.getUserAgent(),
                b.getStatus().name(), b.getStatus().rotulo, b.getNotaAdmin(), b.getPapel(),
                autor == null ? null : autor.getNome(), autor == null ? null : autor.getEmail(),
                b.getTratadoPor() == null ? null : b.getTratadoPor().getNome(), b.getCriadoEm(), b.getAtualizadoEm(), temCaptura);
    }

    // ---------------------------------------------------------------- normalizacao

    /** Tira caracteres de controle, junta linhas em branco demais e corta no limite. Nunca devolve null. */
    static String limparTexto(String texto, int max) {
        if (texto == null) {
            return "";
        }
        String t = texto.replace("\r\n", "\n").replace('\r', '\n');
        t = CONTROLE.matcher(t).replaceAll("");
        t = LINHAS_EM_EXCESSO.matcher(t).replaceAll("\n\n").strip();
        return t.length() > max ? t.substring(0, max).strip() : t;
    }

    static String normalizarPagina(String bruta) {
        if (bruta == null) {
            return null;
        }
        String p = bruta.trim();
        if (!PAGINA.matcher(p).matches()) {
            return null;
        }
        return ID_NUMERICO.matcher(p).replaceAll("/imoveis/{id}");
    }

    static Dispositivo dispositivo(Integer largura) {
        if (largura == null || largura < 768) {
            return Dispositivo.MOBILE;
        }
        return largura < 1024 ? Dispositivo.TABLET : Dispositivo.DESKTOP;
    }

    static String tela(Integer largura, Integer altura) {
        if (largura == null || altura == null || largura < 1 || altura < 1 || largura > 10_000 || altura > 10_000) {
            return null;
        }
        return largura + "x" + altura;
    }

    private static String truncar(String texto, int max) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String t = CONTROLE.matcher(texto).replaceAll("").strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static CategoriaBug categoria(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : CategoriaBug.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static StatusBug status(String valor) {
        try {
            return valor == null || valor.isBlank() ? null : StatusBug.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
