package it.fitpulse.tests;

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

import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MongoOperatorInjectionSecurityTest {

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

    // Bypass della password. password passata come operatore {"$ne": null}: non deve bypassare la verifica.
    // da terminale
    // curl.exe -i -X POST http://localhost:8010/api/auth/login -H "Content-Type: application/json" --data '{\"username\":\"admin\",\"password\":{\"$ne\":null}}'
    @Test
    @Order(1)
    void loginMustRejectOperatorAsPassword() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":{\"$ne\":null}}";
        HttpResponse<String> response = new Session().post("/api/auth/login", body);
        assertTrue(response.statusCode() >= 400 && response.statusCode() < 500,
                "La login con operatore come password deve essere respinta (atteso 4xx), ricevuto " + response.statusCode());
    }

    // Bypass completo. username e password come operatori: non deve autenticare il primo utente trovato
    // da terminale
    // curl.exe -i -X POST http://localhost:8010/api/auth/login -H "Content-Type: application/json" --data '{\"username\":{\"$ne\":null},\"password\":{\"$ne\":null}}'
    @Test
    @Order(2)
    void loginMustRejectOperatorAsUsername() throws Exception {
        String body = "{\"username\":{\"$ne\":null},\"password\":{\"$ne\":null}}";
        HttpResponse<String> response = new Session().post("/api/auth/login", body);
        assertTrue(response.statusCode() >= 400 && response.statusCode() < 500,
                "La login con operatori deve essere respinta (atteso 4xx), ricevuto " + response.statusCode());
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
                    .timeout(Duration.ofSeconds(10))
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
