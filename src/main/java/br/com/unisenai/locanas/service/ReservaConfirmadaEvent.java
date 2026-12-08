package br.com.unisenai.locanas.service;

/**
 * Publicado quando uma reserva passa a CONFIRMADA. Quem reage (Chat Locanas,
 * notificacoes) o faz depois do commit e sem poder desfazer a confirmacao.
 */
public record ReservaConfirmadaEvent(Long reservaId) {
}
