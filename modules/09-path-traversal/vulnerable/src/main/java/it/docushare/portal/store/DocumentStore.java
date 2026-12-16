package it.docushare.portal.store;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Archivio documenti su filesystem, ricreato a ogni avvio in una cartella temporanea.
 *
 * Struttura:
 *   &lt;root&gt;/documents/   area utente: i documenti scaricabili
 *   &lt;root&gt;/private/     area riservata di servizio, FUORI da documents/
 *
 * Il file in private/ rappresenta un segreto che NON deve essere raggiungibile
 * dall'endpoint di download: serve a dimostrare la path traversal.
 */
@Component
public class DocumentStore {

    private Path documentsDir;

    @PostConstruct
    void init() {
        try {
            Path root = Files.createTempDirectory("docushare-");
            documentsDir = Files.createDirectories(root.resolve("documents"));
            Path privateDir = Files.createDirectories(root.resolve("private"));

            write(documentsDir.resolve("benvenuto.txt"),
                    "Benvenuto in DocuShare.\nQui trovi i documenti del tuo spazio personale.\n");
            write(documentsDir.resolve("fattura-2024-07.txt"),
                    "Fattura n. 2024/07\nCliente: Marta Conti\nImporto: 149,00 EUR\nStato: pagata\n");
            write(documentsDir.resolve("nota-interna.txt"),
                    "Promemoria: aggiornare i recapiti di contatto entro fine mese.\n");

            // Segreto di servizio, deliberatamente fuori dall'area documenti.
            write(privateDir.resolve("credentials.properties"),
                    "# Credenziali di servizio DocuShare (staging) - NON esporre\n"
                    + "smtp.username=docushare-mailer\n"
                    + "smtp.password=S3rv1ce!Mailer2024\n"
                    + "storage.master.key=7f3a9c2e-staging-master-key\n");
        } catch (IOException e) {
            throw new UncheckedIOException("Inizializzazione archivio fallita", e);
        }
    }

    public Path documentsDir() {
        return documentsDir;
    }

    public List<String> listNames() {
        List<String> names = new ArrayList<>();
        try (Stream<Path> stream = Files.list(documentsDir)) {
            stream.filter(Files::isRegularFile)
                    .forEach(p -> names.add(p.getFileName().toString()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        names.sort(String::compareTo);
        return names;
    }

    private static void write(Path path, String content) throws IOException {
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }
}
