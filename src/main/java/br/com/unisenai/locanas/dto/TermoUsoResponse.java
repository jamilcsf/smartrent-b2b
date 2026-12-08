package br.com.unisenai.locanas.dto;

import br.com.unisenai.locanas.service.TermoUso;

/** Termo de uso vigente. */
public record TermoUsoResponse(String versao, String titulo, String texto) {

    public static TermoUsoResponse plataforma() {
        return new TermoUsoResponse(
                br.com.unisenai.locanas.service.TermosPlataforma.VERSAO,
                br.com.unisenai.locanas.service.TermosPlataforma.TITULO,
                br.com.unisenai.locanas.service.TermosPlataforma.TEXTO);
    }

    public static TermoUsoResponse atual() {
        return new TermoUsoResponse(TermoUso.VERSAO, TermoUso.TITULO, TermoUso.TEXTO);
    }
}
