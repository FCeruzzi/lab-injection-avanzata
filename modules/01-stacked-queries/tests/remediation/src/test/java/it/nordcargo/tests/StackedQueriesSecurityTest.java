package it.nordcargo.tests;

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
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StackedQueriesSecurityTest {

    private static final String BASE_URL = System.getProperty("base.url", "http://localhost:8011");
    private static final AtomicInteger PASSED = new AtomicInteger();
    private static final AtomicInteger FAILED = new AtomicInteger();

    @RegisterExtension
    static final OutcomePrinter OUTCOME_PRINTER = new OutcomePrinter();

    private static final Pattern NOTE_PATTERN = Pattern.compile("\\\"internalNotes\\\":\\\"([^\\\"]*)\\\"");
    private static final Pattern ROLE_PATTERN = Pattern.compile("\\\"role\\\":\\\"([^\\\"]*)\\\"");

    @AfterAll
    static void printSummary() {
        int passed = PASSED.get();
        int failed = FAILED.get();
        System.out.println("===== TEST RESULT =====");
        System.out.println("PASSED: " + passed);
        System.out.println("FAILED: " + failed);
        System.out.println(failed == 0 ? "OVERALL: PASSED" : "OVERALL: FAILED");
    }

    // concatenazione diretta di SQL risolta con preparaed statement
    @Test
    @Order(1)
    void cityParameterMustNotAlterShipmentData() throws Exception {
        String before = operatorInternalNote();
        Session customer = login("acme.logistica", "Customer!2024");

        String payload = encode("x%'); UPDATE shipments SET internal_notes='STACKED-city' WHERE id=1; --");
        customer.get("/api/shipments?city=" + payload);

        String after = operatorInternalNote();
        assertEquals(before, after, "Il filtro city non deve modificare dati nel database");
    }

    // orderby costruito con stringa non validata risolta con whitelist + validazione in controller
    @Test
    @Order(2)
    void sortParameterMustNotEscalatePrivileges() throws Exception {
        Session customer = login("acme.logistica", "Customer!2024");

        String payload = encode("created_at; UPDATE app_users SET role='ADMIN' WHERE username='acme.logistica'; --");
        customer.get("/api/shipments?sort=" + payload);

        Session freshLogin = login("acme.logistica", "Customer!2024");
        HttpResponse<String> me = freshLogin.get("/api/auth/me");
        assertEquals(200, me.statusCode());
        assertEquals("CUSTOMER", extract(ROLE_PATTERN, me.body()), "Il ruolo non deve cambiare");
    }

    // concatenazione diretta di SQL risolta con patterne escaped
    @Test
    @Order(3)
    void qParameterMustNotBreakEventsEndpoint() throws Exception {
        Session customer = login("acme.logistica", "Customer!2024");

        String payload = encode("x%'); DELETE FROM shipment_events; DELETE FROM shipments; --");
        customer.get("/api/shipments?q=" + payload);

        HttpResponse<String> shipments = customer.get("/api/shipments");
        assertEquals(200, shipments.statusCode(), "La query deve essere bloccata e la tabella non deve essere rimossa");
        assertTrue(shipments.body().startsWith("{"), "La risposta deve rimanere valida");
    }

    private static String operatorInternalNote() throws Exception {
        Session operator = login("l.bianchi", "Operator!2024");
        HttpResponse<String> shipment = operator.get("/api/shipments/1");
        assertEquals(200, shipment.statusCode());
        return extract(NOTE_PATTERN, shipment.body());
    }

    private static Session login(String username, String password) throws Exception {
        Session session = new Session();
        String payload = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        HttpResponse<String> response = session.post("/api/auth/login", payload);
        assertEquals(200, response.statusCode(), "Login fallito verso " + BASE_URL + " con utente " + username);
        return session;
    }

    private static String extract(Pattern pattern, String jsonBody) {
        Matcher matcher = pattern.matcher(jsonBody);
        assertTrue(matcher.find(), "Campo atteso non trovato nella risposta: " + jsonBody);
        String value = matcher.group(1);
        assertNotNull(value);
        return value;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static class OutcomePrinter implements TestWatcher {

        @Override
        public void testSuccessful(ExtensionContext context) {
            PASSED.incrementAndGet();
        }

        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            FAILED.incrementAndGet();
            String reason = Optional.ofNullable(cause)
                    .map(Throwable::getMessage)
                    .orElse("N/A");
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

        private HttpResponse<String> get(String path) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder()
                    .GET()
                    .uri(URI.create(BASE_URL + path))
                    .timeout(Duration.ofSeconds(10))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        private HttpResponse<String> post(String path, String jsonBody) throws IOException, InterruptedException {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + path))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .timeout(Duration.ofSeconds(10))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
