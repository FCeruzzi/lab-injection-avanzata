package it.rulehub.tests;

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

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SpelInjectionSecurityTest {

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

    @Test
    @Order(1)
    void normalNameProducesGreeting() throws Exception {
        Session op = login("r.mauri", "Operator!2024");
        assertGreeting(op, "Mario");
    }

    @Test
    @Order(2)
    void apostropheIsPartOfName() throws Exception {
        Session op = login("r.mauri", "Operator!2024");
        assertGreeting(op, "O'Connor");
    }

    @Test
    @Order(3)
    void typeReferenceIsTreatedAsText() throws Exception {
        Session op = login("r.mauri", "Operator!2024");
        assertGreeting(op, "Mario' + T(java.lang.String).valueOf('-TEST') + '");
    }

    @Test
    @Order(4)
    void operatorsAreTreatedAsText() throws Exception {
        Session op = login("r.mauri", "Operator!2024");
        assertGreeting(op, "Mario' + '1' + '2");
    }

    @Test
    @Order(5)
    void blankNameIsRejected() throws Exception {
        Session op = login("r.mauri", "Operator!2024");
        assertEquals(400, op.post("/api/greetings", "{\"name\":\"  \"}").statusCode());
    }

    @Test
    @Order(6)
    void authenticationIsRequired() throws Exception {
        assertEquals(401, new Session().post("/api/greetings", "{\"name\":\"Mario\"}").statusCode());
    }

    private static void assertGreeting(Session session, String name) throws Exception {
        String encodedName = name.replace("\\", "\\\\").replace("\"", "\\\"");
        HttpResponse<String> response = session.post("/api/greetings", "{\"name\":\"" + encodedName + "\"}");
        assertEquals(200, response.statusCode());
        assertEquals("{\"message\":\"Gentile " + encodedName + "\"}", response.body());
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
    }
}
