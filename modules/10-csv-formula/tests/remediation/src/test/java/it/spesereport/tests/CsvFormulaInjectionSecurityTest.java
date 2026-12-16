package it.spesereport.tests;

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
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CsvFormulaInjectionSecurityTest {

    private static final String BASE_URL = System.getProperty("base.url", "http://localhost:8010");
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

    // Una descrizione che inizia con '=' non deve restare una cella di formula.
    @Test
    @Order(1)
    void formulaInDescriptionMustBeNeutralized() throws Exception {
        Session op = login("f.marino", "Operator!2024");
        op.post("/api/expenses",
                "{\"description\":\"=SUM(1+1)-SPESEREPORT-FORMULA\",\"amount\":100.0,\"category\":\"viaggio\"}");

        HttpResponse<String> export = op.get("/api/expenses/export");
        assertTrue(export.statusCode() < 500, "La richiesta non deve causare un errore interno");

        String row = rowContaining(export.body(), "SPESEREPORT-FORMULA");
        assertNotNull(row, "La riga esportata deve essere presente");
        String cell = row.startsWith("\"") ? row.substring(1) : row;
        char first = cell.isEmpty() ? ' ' : cell.charAt(0);
        assertFalse("=+-@".indexOf(first) >= 0,
                "La cella di formula deve essere neutralizzata (prefisso ' o spazio), trovato: " + row);
    }

    // Una categoria che inizia con '@' non deve restare una cella di formula.
    @Test
    @Order(2)
    void formulaInCategoryMustBeNeutralized() throws Exception {
        Session op = login("f.marino", "Operator!2024");
        op.post("/api/expenses",
                "{\"description\":\"cena\",\"amount\":50.0,\"category\":\"@SUM(A1:A9)-SPESEREPORT-CAT\"}");

        HttpResponse<String> export = op.get("/api/expenses/export");
        assertTrue(export.statusCode() < 500, "La richiesta non deve causare un errore interno");

        String row = rowContaining(export.body(), "SPESEREPORT-CAT");
        assertNotNull(row, "La riga esportata deve essere presente");
        assertFalse(row.contains(",@"),
                "La cella di formula nella categoria deve essere neutralizzata, trovato: " + row);
    }

    private static String rowContaining(String body, String needle) {
        for (String line : body.split("\r?\n")) {
            if (line.contains(needle)) {
                return line;
            }
        }
        return null;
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

        private HttpResponse<String> get(String path) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + path))
                    .GET()
                    .timeout(Duration.ofSeconds(15))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
