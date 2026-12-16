package it.fatturagw.intake.web;

import it.fatturagw.intake.security.AuthInterceptor;
import it.fatturagw.intake.security.SessionUser;
import org.springframework.web.bind.annotation.*;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class InvoiceController {

    // Riceve una fattura XML e ne estrae l'intestatario.
    // VULNERABILE: il DocumentBuilderFactory e' lasciato alla configurazione di
    // default, che consente DTD ed ENTITA' ESTERNE. Una fattura che dichiara una
    // entita' esterna (es. <!ENTITY xxe SYSTEM "file:///...">) la fa risolvere dal
    // parser: il contenuto del file finisce nell'albero XML ed e' leggibile
    // (XML External Entity, XXE).
    @PostMapping("/invoices/parse")
    public Map<String, Object> parse(
            @RequestBody String xml,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (xml == null || xml.isBlank()) {
            throw new InvalidRequestException("corpo XML richiesto");
        }

        String customer;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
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
