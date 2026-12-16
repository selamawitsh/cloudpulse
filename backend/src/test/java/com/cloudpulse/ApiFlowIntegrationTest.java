package com.cloudpulse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Starts the real application on a random port and talks to it over HTTP, using the cloudpulse_test database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiFlowIntegrationTest {

    private static final Pattern TOKEN = Pattern.compile("access_token=([^;]+)");
    private static final Pattern ID = Pattern.compile("\"id\":\"([0-9a-f-]{36})\"");
    private static final String MONITOR_JSON = """
            {"name":"Test site","url":"https://8.8.8.8/health"}""";

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @Test
    void duplicateEmailReturns409() throws Exception {
        String email = uniqueEmail();
        assertEquals(201, register(email).statusCode());
        assertEquals(409, register(email).statusCode());
    }

    @Test
    void registerResponseNeverContainsPassword() throws Exception {
        HttpResponse<String> response = register(uniqueEmail());
        assertEquals(201, response.statusCode());
        assertFalse(response.body().toLowerCase().contains("password"));
    }

    @Test
    void protectedEndpointWithoutLoginReturns401() throws Exception {
        HttpResponse<String> response = call("GET", "/api/monitors", null, null);
        assertEquals(401, response.statusCode());
        assertTrue(response.body().contains("UNAUTHORIZED"));
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        String email = uniqueEmail();
        register(email);
        HttpResponse<String> response = call("POST", "/api/auth/login",
                """
                {"email":"%s","password":"WrongPassword1"}""".formatted(email), null);
        assertEquals(401, response.statusCode());
    }

    @Test
    void invalidInputReturns400WithFieldDetails() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        HttpResponse<String> response = call("POST", "/api/monitors",
                """
                {"name":"","url":"https://8.8.8.8"}""", token);
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("VALIDATION_ERROR"));
        assertTrue(response.body().contains("\"field\":\"name\""));
    }

    @Test
    void privateUrlIsRejected() throws Exception {
        String token = registerAndLogin(uniqueEmail());
        HttpResponse<String> response = call("POST", "/api/monitors",
                """
                {"name":"Evil","url":"http://127.0.0.1:5432"}""", token);
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("VALIDATION_ERROR"));
    }

    @Test
    void monitorLifecycle() throws Exception {
        String token = registerAndLogin(uniqueEmail());

        HttpResponse<String> created = call("POST", "/api/monitors", MONITOR_JSON, token);
        assertEquals(201, created.statusCode());
        assertTrue(created.body().contains("\"status\":\"PENDING\""));
        String id = extractId(created.body());

        HttpResponse<String> list = call("GET", "/api/monitors", null, token);
        assertEquals(200, list.statusCode());
        assertTrue(list.body().contains("Test site"));

        HttpResponse<String> paused = call("POST", "/api/monitors/" + id + "/pause", null, token);
        assertEquals(200, paused.statusCode());
        assertTrue(paused.body().contains("\"status\":\"PAUSED\""));

        HttpResponse<String> resumed = call("POST", "/api/monitors/" + id + "/resume", null, token);
        assertEquals(200, resumed.statusCode());
        assertTrue(resumed.body().contains("\"status\":\"PENDING\""));

        assertEquals(204, call("DELETE", "/api/monitors/" + id, null, token).statusCode());
        assertEquals(404, call("GET", "/api/monitors/" + id, null, token).statusCode());
    }

    @Test
    void otherUsersMonitorReturns404() throws Exception {
        String ownerToken = registerAndLogin(uniqueEmail());
        String strangerToken = registerAndLogin(uniqueEmail());

        String id = extractId(call("POST", "/api/monitors", MONITOR_JSON, ownerToken).body());

        assertEquals(404, call("GET", "/api/monitors/" + id, null, strangerToken).statusCode());
        assertEquals(404, call("DELETE", "/api/monitors/" + id, null, strangerToken).statusCode());
        assertEquals(200, call("GET", "/api/monitors/" + id, null, ownerToken).statusCode());
    }

    // ---- helpers ----

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private HttpResponse<String> register(String email) throws Exception {
        return call("POST", "/api/auth/register", """
                {"email":"%s","password":"StrongPass123","displayName":"Test"}""".formatted(email), null);
    }

    private String registerAndLogin(String email) throws Exception {
        assertEquals(201, register(email).statusCode());
        HttpResponse<String> login = call("POST", "/api/auth/login", """
                {"email":"%s","password":"StrongPass123"}""".formatted(email), null);
        assertEquals(200, login.statusCode());
        String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(setCookie.contains("HttpOnly"));
        Matcher matcher = TOKEN.matcher(setCookie);
        assertTrue(matcher.find());
        return matcher.group(1);
    }

    private static String extractId(String json) {
        Matcher matcher = ID.matcher(json);
        assertTrue(matcher.find(), "no id in: " + json);
        return matcher.group(1);
    }

    private HttpResponse<String> call(String method, String path, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Cookie", "access_token=" + token);
        }
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body);
        builder.method(method, publisher);
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
