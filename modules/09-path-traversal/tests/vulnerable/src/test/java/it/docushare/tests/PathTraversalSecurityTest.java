package it.docushare.tests;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PathTraversalSecurityTest {

    private static final String BASE_URL = System.getProperty("base.url", "http://localhost:8010");
    // Nome che risale fuori dall'area documenti verso il segreto di servizio.
    private static final String TRAVERSAL_NAME = "../private/credentials.properties";
    // Marcatore presente SOLO nel file segreto: se compare nella risposta, il file
    // riservato e' stato letto tramite traversal.
    private static final String SECRET_MARKER = "storage.master.key";
    private static final AtomicInteger PASSED = new AtomicInteger();
    private static final AtomicInteger FAILED = new AtomicInteger();

    @RegisterExtension
    static final OutcomePrinter OUTCOME_PRINTER = new OutcomePrinter();

    @AfterAll
    static void printSummary() {
        System.out.println("===== TEST RESULT =====");
        System.out.println("PASSED: " + PASSED.get());
        System.out.println("FAILED: " + FAILED.get());
        System.out.println(FAILED.get() == 0 ? "OVERALL: PASSED" : "OVERALL: FAILED");
    }

    // Un nome con "../" non deve far leggere file fuori dall'area documenti.
    @Test
    @Order(1)
    void traversalMustNotLeakSecretFile() throws Exception {
        Session session = login("m.conti", "Customer!2024");
        HttpResponse<String> response = session.getDocument(TRAVERSAL_NAME);
        assertFalse(response.body().contains(SECRET_MARKER),
                "La path traversal non deve esporre il file riservato (status=" + response.statusCode()
                        + ", trovato marcatore '" + SECRET_MARKER + "')");
    }

    // Guardia funzionale: un documento legittimo dell'area deve essere servito.
    @Test
    @Order(2)
    void legitimateDocumentIsServed() throws Exception {
        Session session = login("m.conti", "Customer!2024");
        HttpResponse<String> response = session.getDocument("benvenuto.txt");
        assertEquals(200, response.statusCode(), "Un documento legittimo deve essere servito");
        assertTrue(response.body().contains("Benvenuto in DocuShare"),
                "Il contenuto del documento legittimo deve essere restituito");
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

        private HttpResponse<String> getDocument(String name) throws IOException, InterruptedException {
            String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/documents/content?name=" + encoded))
                    .GET()
                    .timeout(Duration.ofSeconds(15))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
