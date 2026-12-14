package br.com.swconsultoria.nfe;

import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.DocumentoEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.dom.enuns.ServicosEnum;
import br.com.swconsultoria.nfe.schemas_eventos.DetEvento110001;
import br.com.swconsultoria.nfe.schemas_eventos.DetEvento211122;
import br.com.swconsultoria.nfe.schemas_eventos.DetEvento211134;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEnvEventoGenerico;
import br.com.swconsultoria.nfe.util.EventoGenericoUtil;
import br.com.swconsultoria.nfe.util.XmlNfeUtil;
import mockit.Mock;
import mockit.MockUp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Envio do evento genérico assinado com certificado A3: o serviço sai do XML assinado, como no EventoGenerico. O
 * 211122 da NT 2026.011, e o cancelamento 110001 dele, vão para o Ambiente Nacional; os demais, para a SVRS.
 */
class EventoGenericoA3Test {

    private static final String CHAVE = "52261209158456000159550010000731791567812345";
    private static final String RET_EVENTO_XML =
            "<retEnvEvento versao=\"1.00\" xmlns=\"http://www.portalfiscal.inf.br/nfe\">" +
            "<idLote>1</idLote><tpAmb>2</tpAmb><verAplic>TESTE</verAplic>" +
            "<cOrgao>91</cOrgao><cStat>128</cStat>" +
            "<xMotivo>Lote de Evento Processado</xMotivo>" +
            "</retEnvEvento>";

    private ConfiguracoesNfe config;
    private final AtomicReference<ServicosEnum> servicoEnviado = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        config = new ConfiguracoesNfe();
        config.setEstado(EstadosEnum.GO);
        config.setAmbiente(AmbienteEnum.HOMOLOGACAO);
        config.setZoneId(ZoneId.of("America/Sao_Paulo"));

        new MockUp<EventosA3>() {
            @Mock
            String enviarEvento(ConfiguracoesNfe cfg, String xmlAssinado, ServicosEnum tipoEvento, boolean valida,
                    DocumentoEnum tipoDocumento) {
                servicoEnviado.set(tipoEvento);
                return RET_EVENTO_XML;
            }
        };
    }

    private String xml(Object detEvento, Class<?> clazz, EventosEnum tipo) throws Exception {
        Evento evento = new Evento();
        evento.setChave(CHAVE);
        evento.setCnpj("09158456000159");
        evento.setDataEvento(LocalDateTime.of(2027, 1, 18, 10, 0, 0));
        evento.setSequencia(1);
        evento.setDetEvento(detEvento);
        return XmlNfeUtil.objectToXml(EventoGenericoUtil.montaEvento(evento, clazz, tipo, config));
    }

    private static DetEvento211122 creditoCbsDevolucao() {
        DetEvento211122 det = new DetEvento211122();
        det.setVersao("1.00");
        det.setDescEvento("Solicitação de Apropriação de Crédito de CBS relativo a bens recebidos em devolução de vendas anteriores a janeiro/2027");
        det.setCOrgaoAutor("52");
        det.setTpAutor("1");
        det.setVerAplic("1.0");
        DetEvento211122.GCreditoCBS credito = new DetEvento211122.GCreditoCBS();
        credito.setNItem("1");
        credito.setVCredCBS("10.00");
        det.getGCreditoCBS().add(credito);
        return det;
    }

    private static DetEvento211134 aceiteCreditoNotaDebito() {
        DetEvento211134 det = new DetEvento211134();
        det.setVersao("1.00");
        det.setDescEvento("Aceite de crédito na apuração por emissão de nota de débito");
        det.setCOrgaoAutor("52");
        det.setTpAutor("2");
        det.setVerAplic("1.0");
        det.setIndAceitacao("1");
        return det;
    }

    private static DetEvento110001 cancelamentoDe(String tpEventoAut) {
        DetEvento110001 det = new DetEvento110001();
        det.setVersao("1.00");
        det.setDescEvento("Cancelamento de Evento");
        det.setCOrgaoAutor("52");
        det.setVerAplic("1.0");
        det.setTpEventoAut(tpEventoAut);
        det.setNProtEvento("152270000000001");
        return det;
    }

    @Test
    void creditoDeCbsNaDevolucaoVaiParaOAmbienteNacional() throws Exception {
        String xml = xml(creditoCbsDevolucao(), DetEvento211122.class,
                EventosEnum.APROPRIACAO_CREDITO_CBS_DEVOLUCAO_ANTERIOR_2027);

        TRetEnvEventoGenerico retorno = EventoGenericoA3.eventoGenericoA3(config, false, xml);

        assertEquals(ServicosEnum.EVENTO_GENERICO_AN, servicoEnviado.get());
        assertEquals("128", retorno.getCStat());
    }

    @Test
    void cancelamentoVaiParaOAmbienteDoEventoCancelado() throws Exception {
        EventoGenericoA3.eventoGenericoA3(config, false,
                xml(cancelamentoDe("211122"), DetEvento110001.class, EventosEnum.CANCELAMENTO_EVENTO));
        assertEquals(ServicosEnum.EVENTO_GENERICO_AN, servicoEnviado.get());

        EventoGenericoA3.eventoGenericoA3(config, false,
                xml(cancelamentoDe("211134"), DetEvento110001.class, EventosEnum.CANCELAMENTO_EVENTO));
        assertEquals(ServicosEnum.EVENTO_GENERICO, servicoEnviado.get());
    }

    @Test
    void demaisEventosVaoParaASvrs() throws Exception {
        EventoGenericoA3.eventoGenericoA3(config, false,
                xml(aceiteCreditoNotaDebito(), DetEvento211134.class, EventosEnum.ACEITE_CREDITO_NOTA_DEBITO));

        assertEquals(ServicosEnum.EVENTO_GENERICO, servicoEnviado.get());
    }
}
