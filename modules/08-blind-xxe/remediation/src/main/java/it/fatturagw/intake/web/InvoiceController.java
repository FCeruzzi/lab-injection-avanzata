package it.fatturagw.intake.web;

import it.fatturagw.intake.security.AuthInterceptor;
import it.fatturagw.intake.security.SessionUser;
import org.springframework.web.bind.annotation.*;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class InvoiceController {

    private static final int MAX_LENGTH = 100_000;

    // Riceve una fattura XML e ne estrae l'intestatario.
    // CORRETTO: il DocumentBuilderFactory e' configurato in modo sicuro contro XXE.
    // La difesa primaria e' "disallow-doctype-decl": qualsiasi DTD fa fallire il
    // parsing, quindi nessuna entita' (interna o esterna) puo' essere dichiarata.
    // In aggiunta vengono disabilitate entita' esterne, DTD esterni e XInclude.
    @PostMapping("/invoices/parse")
    public Map<String, Object> parse(
            @RequestBody String xml,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (xml == null || xml.isBlank()) {
            throw new InvalidRequestException("corpo XML richiesto");
        }
        if (xml.length() > MAX_LENGTH) {
            throw new InvalidRequestException("XML troppo grande");
        }

        String customer;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // Difesa primaria: vietare del tutto le dichiarazioni DOCTYPE/DTD.
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            // Difese ridondanti (in profondita').
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xml)));
            NodeList nodes = doc.getElementsByTagName("customer");
            customer = nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent();
        } catch (Exception e) {
            throw new InvalidRequestException("XML non valido");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("customer", customer);
        return result;
    }
}
