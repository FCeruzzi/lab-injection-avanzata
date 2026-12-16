package it.fatturagw.tests;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BlindXxeSecurityTest {

    private static final String BASE_URL = System.getProperty("base.url", "http://localhost:8010");
    private static final String SECRET_MARKER = "FATTURAGW-SECRET-7a1b9c";
    private static final AtomicInteger PASSED = new AtomicInteger();
    private static final AtomicInteger FAILED = new AtomicInteger();

    // File "riservato" locale (del lab), scritto dal processo di test sulla stessa
    // macchina del server: un XXE funzionante riuscirebbe a leggerne il contenuto.
    private static String entityUri;

    @RegisterExtension
    static final OutcomePrinter OUTCOME_PRINTER = new OutcomePrinter();

    @BeforeAll
    static void createLabSecret() throws Exception {
        Path labFile = Files.createTempFile("fatturagw-lab-", ".txt");
        Files.writeString(labFile, SECRET_MARKER);
        labFile.toFile().deleteOnExit();
        entityUri = labFile.toUri().toString();
    }

    @AfterAll
    static void printSummary() {
        System.out.println("===== TEST RESULT =====");
        System.out.println("PASSED: " + PASSED.get());
        System.out.println("FAILED: " + FAILED.get());
        System.out.println(FAILED.get() == 0 ? "OVERALL: PASSED" : "OVERALL: FAILED");
    }

    // Una entita' esterna che punta a un file locale non deve essere risolta.
    @Test
    @Order(1)
    void externalEntityFileReadMustBeBlocked() throws Exception {
        Session op = login("n.gallo", "Operator!2024");
        String xml = "<?xml version=\"1.0\"?>\n"
                + "<!DOCTYPE invoice [ <!ENTITY xxe SYSTEM \"" + entityUri + "\"> ]>\n"
                + "<invoice><customer>&xxe;</customer></invoice>";

        HttpResponse<String> response = op.postXml("/api/invoices/parse", xml);
        assertTrue(response.statusCode() < 500, "La richiesta non deve causare un errore interno");
        assertFalse(response.body().contains(SECRET_MARKER),
                "L'entita' esterna non deve essere risolta: nessuna lettura di file via XXE");
    }

    // Una fattura con DTD (DOCTYPE) deve essere rifiutata dal parser.
    @Test
    @Order(2)
    void doctypeMustBeRejected() throws Exception {
        Session op = login("n.gallo", "Operator!2024");
        String xml = "<?xml version=\"1.0\"?>\n"
                + "<!DOCTYPE invoice [ <!ENTITY a \"FatturaGW\"> ]>\n"
                + "<invoice><customer>&a;</customer></invoice>";

        HttpResponse<String> response = op.postXml("/api/invoices/parse", xml);
        assertTrue(response.statusCode() >= 400 && response.statusCode() < 500,
                "Un documento con DOCTYPE/DTD deve essere rifiutato (atteso errore client), ricevuto: "
                        + response.statusCode());
    }

    private static Session login(String username, String password) throws Exception {
        Session session = new Session();
        String payload = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        HttpResponse<String> response = session.post("/api/auth/login", payload);
        assertEquals(200, response.statusCode(), "Login fallito verso " + BASE_URL + " con utente " + username);
        return session;
    }

    private static class OutcomePrinter implements TestWatcher {
        @Override
        public void testSuccessful(ExtensionContext context) {
            PASSED.incrementAndGet();
        }

        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            FAILED.incrementAndGet();
            String reason = Optional.ofNullable(cause).map(Throwable::getMessage).orElse("N/A");
            System.out.println("[FAILED] " + context.getDisplayName() + " -> " + reason);
        }
    }

    private static class Session {
        private final HttpClient client;

        private Session() {
            CookieManager cookieManager = new CookieManager();
            cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
            this.client = HttpClient.newBuilder()
                    .cookieHandler(cookieManager)
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();
        }

        private HttpResponse<String> post(String path, String jsonBody) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + path))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .timeout(Duration.ofSeconds(15))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        private HttpResponse<String> postXml(String path, String xmlBody) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + path))
                    .header("Content-Type", "application/xml")
                    .POST(HttpRequest.BodyPublishers.ofString(xmlBody))
                    .timeout(Duration.ofSeconds(15))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
