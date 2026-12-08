package br.com.unisenai.locanas.service;

/**
 * Termo de uso do anunciante. A versao e gravada em cada aceite; ao mudar o
 * texto, incremente a versao para que a auditoria saiba o que foi aceito.
 *
 * <p>O texto abaixo e um modelo de trabalho e precisa de revisao juridica
 * antes de ir a producao.
 */
public final class TermoUso {

    public static final String VERSAO = "1.2";

    public static final String TITULO = "Termo de uso e responsabilidade do anunciante";

    // TODO(juridico) - PENDENTE DE REVISAO: a versao 1.1 (2026-12-03) acrescentou o item 3 (conteudo gerado ou
    // alterado por IA) e reescreveu o item de contato (agora so pelo Chat Locanas). Os aceites anteriores continuam
    // registrados com a versao que foi aceita; a versao vigente e pedida na proxima criacao, publicacao ou
    // confirmacao de edicao. A 1.2 so troca o nome do chat (marca Locanas).
    public static final String TEXTO = """
            1. Veracidade das informações. O anunciante declara que todas as informações, fotos e vídeos \
            do anúncio são verdadeiros, atuais e retratam fielmente o imóvel, e que possui direito de \
            anunciá-lo.

            2. Direitos sobre o conteúdo. O anunciante declara ser titular dos direitos das imagens e \
            vídeos enviados ou ter autorização para usá-los, e autoriza a plataforma a exibi-los no \
            catálogo.

            3. Conteúdo com inteligência artificial. Conteúdos gerados ou substancialmente alterados por \
            ferramentas de inteligência artificial deverão ser identificados como tais e não poderão induzir \
            o interessado a erro sobre características reais do imóvel, incluindo dimensões, ambientes, vista, \
            localização, equipamentos, áreas de lazer ou serviços disponíveis. O anunciante permanece \
            responsável pela veracidade das informações e pelo uso lícito do conteúdo.

            4. Preço e reservas. O preço em vigor no momento da criação de uma reserva é o preço dessa \
            reserva: alterações posteriores de preço ou de anúncio não afetam reservas já criadas, que \
            devem ser honradas nas condições originais.

            5. Alterações de anúncio. Ao editar um anúncio publicado, o anunciante está ciente de que ele \
            ficará fora do ar durante a edição e por mais um período após a confirmação das alterações, \
            sem receber novas reservas. Reservas existentes não são canceladas.

            6. Contato. O contato com interessados e hóspedes acontece pelo Chat Locanas da plataforma, e o \
            anunciante concorda em tratar das reservas por esse canal.

            7. Registro. O aceite deste termo é registrado com data, hora, versão e endereço IP.
            """;

    private TermoUso() {
    }
}
