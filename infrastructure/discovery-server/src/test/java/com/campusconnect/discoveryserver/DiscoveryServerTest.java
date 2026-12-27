package com.campusconnect.discoveryserver;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "EUREKA_USERNAME=test-user",
        "EUREKA_PASSWORD=test-password",
        "eureka.server.use-read-only-response-cache=false"
})
class DiscoveryServerTest {

    private static final String RIGHT_PASSWORD = basic("test-user", "test-password");
    private static final String WRONG_PASSWORD = basic("test-user", "guess");

    private static final String USER_SERVICE_INSTANCE = """
            {"instance": {
                "instanceId": "user-service-test-1",
                "app": "USER-SERVICE",
                "hostName": "localhost",
                "ipAddr": "127.0.0.1",
                "status": "UP",
                "port": {"$": 8081, "@enabled": "true"},
                "dataCenterInfo": {
                    "@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo",
                    "name": "MyOwn"
                }
            }}
            """;

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Test
    void aServiceWithThePasswordCanRegisterAndBeFound() throws Exception {
        HttpResponse<String> registered = send(register(RIGHT_PASSWORD));
        assertThat(registered.statusCode()).isEqualTo(204);

        HttpResponse<String> found = send(get("/eureka/apps/USER-SERVICE").header("Authorization", RIGHT_PASSWORD));
        assertThat(found.statusCode()).isEqualTo(200);
        assertThat(found.body()).contains("user-service-test-1", "\"status\":\"UP\"");
    }

    @Test
    void withoutThePasswordNothingCanBeReadOrRegistered() throws Exception {
        assertThat(send(get("/eureka/apps")).statusCode()).isEqualTo(401);
        assertThat(send(get("/eureka/apps").header("Authorization", WRONG_PASSWORD)).statusCode()).isEqualTo(401);
        assertThat(send(register(WRONG_PASSWORD)).statusCode()).isEqualTo(401);
        assertThat(send(get("/")).statusCode()).isEqualTo(401);
    }

    @Test
    void healthIsOpenForContainerChecks() throws Exception {
        HttpResponse<String> health = send(get("/actuator/health"));

        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("\"status\":\"UP\"");
    }

    private HttpRequest.Builder register(String authorization) {
        return HttpRequest.newBuilder(uri("/eureka/apps/USER-SERVICE"))
                .header("Authorization", authorization)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(USER_SERVICE_INSTANCE));
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(uri(path)).header("Accept", "application/json").GET();
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
