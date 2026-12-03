package br.com.unisenai.smartrent.service;

/**
 * Termos de Uso e Politica de Privacidade da plataforma, aceitos no cadastro (por senha ou pelo Google).
 * A versao e gravada no usuario; ao mudar o texto, incremente a versao.
 *
 * <p>Nao confundir com {@link TermoUso}, que e o termo especifico do anunciante, aceito a cada anuncio.
 */
public final class TermosPlataforma {

    public static final String VERSAO = "1.0";

    public static final String TITULO = "Termos de Uso e Política de Privacidade do SmartRent B2B";

    // TODO(juridico) - PENDENTE DE REVISAO: texto-modelo de trabalho, redigido a partir do que a plataforma
    // faz hoje. Precisa ser revisado pelo setor juridico (inclusive base legal da LGPD e foro) antes de producao.
    public static final String TEXTO = """
            1. Sobre a plataforma. O SmartRent B2B é uma plataforma de gestão e reserva de imóveis para \
            temporada em Canasvieiras, Florianópolis/SC. Ao criar a conta você declara ter lido e aceitar \
            estes termos.

            2. Sua conta. Você é responsável pelas informações do cadastro, por manter sua senha em sigilo e \
            pelas ações feitas na sua conta. Informe dados verdadeiros e mantenha o e-mail atualizado. Há \
            dois tipos de acesso: cliente (reserva imóveis) e gestor (anuncia e administra imóveis).

            3. Uso adequado. É proibido usar a plataforma para fraudar reservas, anunciar imóveis que não \
            pertencem ao anunciante, enviar conteúdo ilícito ou ofensivo, burlar a moderação ou tentar \
            acessar dados de outras pessoas. Contas podem ser restringidas ou encerradas em caso de abuso.

            4. Reservas, preços e cancelamentos. O preço e as regras de cancelamento vigentes quando a \
            reserva é criada são os que valem para ela. Cancelamentos e reembolsos seguem a política exibida \
            na plataforma.

            5. Dados pessoais (LGPD). Tratamos nome, e-mail, dados de acesso e de uso para criar e manter a \
            conta, processar reservas, enviar avisos sobre elas e proteger a plataforma. Coletamos também \
            métricas anônimas de navegação para melhorar o serviço. Não vendemos seus dados. As conversas do \
            SmartChat podem ser analisadas por filtros automáticos de segurança e, em caso de denúncia, por \
            moderadores.

            6. Seus direitos. Você pode consultar e corrigir seus dados em Meu perfil e pedir a exclusão \
            dos dados. O pedido passa por análise e algumas informações podem ser mantidas pelo prazo \
            exigido em lei (por exemplo, registros de reservas e pagamentos).

            7. Mudanças. Estes termos podem ser atualizados; a versão aceita fica registrada junto da sua \
            conta, com a data do aceite.

            8. Contato. Dúvidas sobre estes termos ou sobre seus dados: use o SmartChat ou o e-mail de \
            suporte informado na plataforma.
            """;

    private TermosPlataforma() {
    }
}
