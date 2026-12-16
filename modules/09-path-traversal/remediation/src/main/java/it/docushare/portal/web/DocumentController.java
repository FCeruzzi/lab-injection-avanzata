package it.docushare.portal.web;

import it.docushare.portal.security.AuthInterceptor;
import it.docushare.portal.security.SessionUser;
import it.docushare.portal.store.DocumentStore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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

    // CORRETTO: il nome viene risolto contro l'area documenti e normalizzato; se il
    // percorso risultante esce dall'area, non e' un file regolare o non si trova
    // direttamente nell'area, la richiesta e' respinta. Difesa in profondita': solo i
    // nomi dell'elenco noto sono scaricabili.
    @GetMapping("/documents/content")
    public Map<String, Object> content(
            @RequestParam("name") String name,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) throws Exception {
        Path base = store.documentsDir().toRealPath();
        Path resolved = base.resolve(name).normalize();
        if (!resolved.startsWith(base)
                || !Files.isRegularFile(resolved)
                || !base.equals(resolved.getParent())) {
            throw new InvalidRequestException("Documento non valido");
        }
        String safeName = resolved.getFileName().toString();
        if (!store.listNames().contains(safeName)) {
            throw new InvalidRequestException("Documento non valido");
        }
        String content = Files.readString(resolved, StandardCharsets.UTF_8);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", safeName);
        result.put("content", content);
        return result;
    }
}
