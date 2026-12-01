package br.com.unisenai.smartrent.service;

import br.com.unisenai.smartrent.model.Endereco;
import br.com.unisenai.smartrent.model.Imovel;
import br.com.unisenai.smartrent.model.enums.TipoImovel;
import br.com.unisenai.smartrent.service.mercado.Cenario;
import br.com.unisenai.smartrent.service.mercado.DadosDeTeste;
import br.com.unisenai.smartrent.service.mercado.DadosMercado;
import br.com.unisenai.smartrent.service.mercado.Estrategia;
import br.com.unisenai.smartrent.service.mercado.GrupoQuartos;
import br.com.unisenai.smartrent.service.mercado.LocalidadeCoberta;
import br.com.unisenai.smartrent.service.mercado.MotorPrevisao;
import br.com.unisenai.smartrent.service.mercado.PrevisaoMes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Motor de previsao: formulas do desenho, conferidas com valores calculados a mao sobre os dados reais. */
class MotorPrevisaoTest {

    private final MotorPrevisao motor = new MotorPrevisao();
    private final DadosMercado dados = DadosDeTeste.canasvieiras();

    private static void perto(String esperado, BigDecimal real) {
        assertTrue(real.subtract(new BigDecimal(esperado)).abs().compareTo(new BigDecimal("0.02")) <= 0,
                () -> "esperado " + esperado + ", veio " + real);
    }

    private PrevisaoMes janeiro(Estrategia e) {
        return motor.prever(dados, GrupoQuartos.DOIS, e, YearMonth.of(2027, 1), 1).get(0);
    }

    @Test
    @DisplayName("CT1210 - Janeiro, 2 quartos, mercado: os tres cenarios com os valores exatos")
    void valoresExatos() {
        PrevisaoMes m = janeiro(Estrategia.MERCADO);

        var provavel = m.cenarios().get(Cenario.PROVAVEL);
        perto("901.75", provavel.diaria());
        perto("88.6", provavel.ocupacao());
        perto("14257.94", provavel.faturamento());

        var conservador = m.cenarios().get(Cenario.CONSERVADOR);
        perto("833.41", conservador.diaria());
        perto("88.6", conservador.ocupacao());
        perto("13640.52", conservador.faturamento());

        var otimista = m.cenarios().get(Cenario.OTIMISTA);
        perto("901.75", otimista.diaria());
        perto("95.4", otimista.ocupacao());
        perto("15920.63", otimista.faturamento());
    }

    @Test
    @DisplayName("CT1211 - Estrategia muda so a diaria: ocupacao e faturamento sao numeros de mercado")
    void estrategia() {
        var mercado = janeiro(Estrategia.MERCADO).cenarios().get(Cenario.PROVAVEL);
        var premium = janeiro(Estrategia.PREMIUM).cenarios().get(Cenario.PROVAVEL);
        var ocupar = janeiro(Estrategia.OCUPAR).cenarios().get(Cenario.PROVAVEL);

        perto("1037.01", premium.diaria());
        perto("811.57", ocupar.diaria());
        assertEquals(mercado.ocupacao(), premium.ocupacao());
        assertEquals(mercado.faturamento(), ocupar.faturamento());
    }

    @Test
    @DisplayName("CT1212 - Doze meses a partir de dezembro atravessam o ano; cada mes usa o mesmo mes de 2025")
    void viradaDeAno() {
        List<PrevisaoMes> p = motor.prever(dados, GrupoQuartos.STUDIO_1, Estrategia.MERCADO, YearMonth.of(2026, 12), 12);

        assertEquals(12, p.size());
        assertEquals(YearMonth.of(2026, 12), p.get(0).mes());
        assertEquals(YearMonth.of(2027, 1), p.get(1).mes());
        assertEquals(YearMonth.of(2027, 11), p.get(11).mes());
        assertEquals(0, new BigDecimal("611").compareTo(p.get(0).diariaBase()));
        assertEquals(0, new BigDecimal("696").compareTo(p.get(1).diariaBase()));
    }

    @Test
    @DisplayName("CT1213 - Em todos os meses e tamanhos: conservador <= provavel <= otimista e ocupacao entre 0 e 100")
    void cenariosOrdenados() {
        for (GrupoQuartos g : GrupoQuartos.values()) {
            for (PrevisaoMes m : motor.prever(dados, g, Estrategia.MERCADO, YearMonth.of(2027, 1), 12)) {
                var c = m.cenarios().get(Cenario.CONSERVADOR);
                var p = m.cenarios().get(Cenario.PROVAVEL);
                var o = m.cenarios().get(Cenario.OTIMISTA);
                assertTrue(c.faturamento().compareTo(p.faturamento()) <= 0, g + " " + m.mes());
                assertTrue(p.faturamento().compareTo(o.faturamento()) <= 0, g + " " + m.mes());
                assertTrue(c.diaria().compareTo(p.diaria()) <= 0, g + " " + m.mes());
                assertTrue(p.ocupacao().compareTo(o.ocupacao()) <= 0, g + " " + m.mes());
                for (var v : m.cenarios().values()) {
                    assertTrue(v.ocupacao().signum() >= 0 && v.ocupacao().compareTo(new BigDecimal("100")) <= 0);
                }
            }
        }
    }

    @Test
    @DisplayName("CT1214 - Ocupacao nunca passa de 100 nem fica negativa, mesmo com dados extremos")
    void ocupacaoLimitada() {
        var extremos = DadosDeTeste.comOcupacaoMensal(new BigDecimal("99.5"));
        var alto = motor.prever(extremos, GrupoQuartos.DOIS, Estrategia.MERCADO, YearMonth.of(2027, 1), 1).get(0);
        assertEquals(0, new BigDecimal("100").compareTo(alto.cenarios().get(Cenario.OTIMISTA).ocupacao()));

        var baixos = DadosDeTeste.comOcupacaoMensal(new BigDecimal("3"));
        var baixo = motor.prever(baixos, GrupoQuartos.TRES_OU_MAIS, Estrategia.MERCADO, YearMonth.of(2027, 1), 1).get(0);
        assertEquals(0, BigDecimal.ZERO.compareTo(baixo.cenarios().get(Cenario.PROVAVEL).ocupacao()));
        assertTrue(baixo.cenarios().get(Cenario.CONSERVADOR).faturamento().signum() >= 0);
    }

    @Test
    @DisplayName("CT1215 - Fator de sazonalidade: diaria do mes sobre a diaria anual")
    void sazonalidade() {
        assertEquals(new BigDecimal("1.49"), motor.fatorSazonalidade(dados, 1));
        assertEquals(new BigDecimal("0.43"), motor.fatorSazonalidade(dados, 8));
    }

    @Test
    @DisplayName("CT1216 - Quartos: nulo, zero e um sao studio/1; dois; tres ou mais")
    void grupos() {
        assertEquals(GrupoQuartos.STUDIO_1, GrupoQuartos.de(null));
        assertEquals(GrupoQuartos.STUDIO_1, GrupoQuartos.de(0));
        assertEquals(GrupoQuartos.STUDIO_1, GrupoQuartos.de(1));
        assertEquals(GrupoQuartos.DOIS, GrupoQuartos.de(2));
        assertEquals(GrupoQuartos.TRES_OU_MAIS, GrupoQuartos.de(3));
        assertEquals(GrupoQuartos.TRES_OU_MAIS, GrupoQuartos.de(7));
    }

    private static Imovel em(String bairro, String cidade, String uf) {
        Endereco e = new Endereco();
        e.setBairro(bairro);
        e.setCidade(cidade);
        e.setEstado(uf);
        Imovel i = new Imovel();
        i.setEndereco(e);
        return i;
    }

    @Test
    @DisplayName("CT1217 - Cobertura: so Canasvieiras de Florianopolis/SC, ignorando caixa, espacos e acentos")
    void cobertura() {
        assertTrue(LocalidadeCoberta.cobre(em("Canasvieiras", "Florianopolis", "SC")));
        assertTrue(LocalidadeCoberta.cobre(em("  CANASVIEIRAS ", "Florianópolis", "sc")));
        assertFalse(LocalidadeCoberta.cobre(em("Canasvieiras", "Palhoça", "SC")));
        assertFalse(LocalidadeCoberta.cobre(em("Canasvieiras", "Florianopolis", "PR")));
        assertFalse(LocalidadeCoberta.cobre(em("Ingleses", "Florianopolis", "SC")));
        assertFalse(LocalidadeCoberta.cobre(new Imovel()));
        assertFalse(LocalidadeCoberta.cobre(em(null, null, null)));
    }

    @Test
    @DisplayName("CT1218 - Pousada, chale e outros sao referencia aproximada (a fonte cobre apartamentos e casas)")
    void tipoAproximado() {
        for (TipoImovel t : new TipoImovel[]{TipoImovel.APARTAMENTO, TipoImovel.CASA, TipoImovel.KITNET, TipoImovel.LOFT}) {
            assertFalse(LocalidadeCoberta.tipoAproximado(t), t.name());
        }
        for (TipoImovel t : new TipoImovel[]{TipoImovel.POUSADA, TipoImovel.CHALE, TipoImovel.OUTRO}) {
            assertTrue(LocalidadeCoberta.tipoAproximado(t), t.name());
        }
    }
}
