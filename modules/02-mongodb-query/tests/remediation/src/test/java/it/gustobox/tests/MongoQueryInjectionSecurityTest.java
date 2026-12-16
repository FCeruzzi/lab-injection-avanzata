package it.gustobox.tests;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MongoQueryInjectionSecurityTest {

    private static final String BASE_URL = System.getProperty("base.url", "http://localhost:8011");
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

    // Un cliente concatena nel parametro q un query document che annulla lo scope (customerId $ne 0) permettendo di prendere dati di altri clienti
    //x" }, "customerId": { "$ne": 0 }, "orderCode": { "$regex": ".*
    @Test
    @Order(1)
    void customerSearchMustNotLeakOtherCustomersOrders() throws Exception {
        Session customer = login("bar.centrale", "Customer!2024");
        String payload = encode("x\" }, \"customerId\": { \"$ne\": 0 }, \"orderCode\": { \"$regex\": \".*");
        HttpResponse<String> response = customer.get("/api/orders?q=" + payload);
        assertTrue(response.statusCode() < 500, "La richiesta non deve causare un errore interno");
        assertFalse(response.body().contains("GB-2001"), "Un cliente non deve vedere ordini di altri clienti");
        assertFalse(response.body().contains("Pizza Napoli"), "Nessun dato di altri clienti deve trapelare");
    }

    // Un cliente concatena nel parametro q un customerId diverso dal proprio per avere dati di un altro utente specifico
    //x" }, "customerId": 2, "orderCode": { "$regex": ".*
    @Test
    @Order(2)
    void customerMustNotForgeCustomerScope() throws Exception {
        Session customer = login("bar.centrale", "Customer!2024");
        String payload = encode("x\" }, \"customerId\": 2, \"orderCode\": { \"$regex\": \".*");
        HttpResponse<String> response = customer.get("/api/orders?q=" + payload);
        assertTrue(response.statusCode() < 500, "La richiesta non deve causare un errore interno");
        assertFalse(response.body().contains("GB-2001"), "Il cliente non deve forzare lo scope su un altro customerId");
    }

    private static Session login(String username, String password) throws Exception {
        Session session = new Session();
        String payload = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        HttpResponse<String> response = session.post("/api/auth/login", payload);
        assertEquals(200, response.statusCode(), "Login fallito verso " + BASE_URL + " con utente " + username);
        return session;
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
