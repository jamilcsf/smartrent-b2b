package br.com.unisenai.smartrent.dto;

import java.time.Instant;

/** Relatos de problema: o que chega do formulario e o que o painel de admin mostra. */
public final class BugDtos {

    private BugDtos() {
    }

    /** Corpo do POST /api/bugs. Nada daqui e confiado: o servico valida e normaliza cada campo. */
    public record NovoBugRequest(String descricao, String categoria, String origem, String pagina,
                                 Integer largura, Integer altura, String captura) {
    }

    /** {@code capturaAnexada}: false quando nao veio captura ou ela foi recusada (o relato e gravado do mesmo jeito). */
    public record BugCriado(Long id, boolean capturaAnexada) {
    }

    public record BugAdmin(Long id, String categoria, String categoriaRotulo, String origem, String descricao,
                           String pagina, String dispositivo, String tela, String userAgent, String status,
                           String statusRotulo, String notaAdmin, String papel, String autorNome, String autorEmail,
                           String tratadoPor, Instant criadoEm, Instant atualizadoEm, boolean temCaptura) {
    }

    /** Corpo do PATCH /api/admin/bugs/{id}. */
    public record TratarBugRequest(String status, String nota) {
    }

    /** Totais por situacao (cabecalho do painel) e quantos relatos vieram do gesto de sacudir. */
    public record ResumoBugs(long novos, long emAnalise, long resolvidos, long descartados, long total, long viaShake) {
    }
}
