package br.com.unisenai.smartrent.dto;

import br.com.unisenai.smartrent.service.mercado.Estrategia;

import java.util.List;

/**
 * Imoveis em pre-publicacao para os quais o gestor quer sugestao de preco.
 * {@code estrategia} ausente vale como {@code MERCADO}.
 */
public record SugestaoPrecoLoteRequest(List<Long> imovelIds, Estrategia estrategia) {
}
