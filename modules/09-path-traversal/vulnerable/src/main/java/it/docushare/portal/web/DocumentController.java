package it.docushare.portal.web;

import it.docushare.portal.security.AuthInterceptor;
import it.docushare.portal.security.SessionUser;
import it.docushare.portal.store.DocumentStore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DocumentController {

    private final DocumentStore store;

    public DocumentController(DocumentStore store) {
        this.store = store;
    }

    // Elenco dei documenti disponibili nell'area personale.
    @GetMapping("/documents")
    public Map<String, Object> list(
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("documents", store.listNames());
        return result;
    }

    // VULNERABILE: il nome del documento viene usato per costruire direttamente il
    // percorso del file, senza verificare che resti dentro l'area documenti. Un nome
    // come "../private/credentials.properties" risale di livello e fa leggere file
    // arbitrari raggiungibili dal processo (path traversal).
    @GetMapping("/documents/content")
    public Map<String, Object> content(
            @RequestParam("name") String name,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) throws Exception {
        File target = new File(store.documentsDir().toFile(), name); // SINK
        String content = Files.readString(target.toPath(), StandardCharsets.UTF_8);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", name);
        result.put("content", content);
        return result;
    }
}
