package com.example.orders;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.*;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderFlowIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    static WireMockServer wiremock;

    @BeforeAll
    static void startWiremock() {
        wiremock = new WireMockServer(options().dynamicPort());
        wiremock.start();
    }

    @AfterAll
    static void stopWiremock() {
        wiremock.stop();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        String base = "http://localhost:" + wiremock.port();
        r.add("clients.payment.base-url", () -> base);
        r.add("clients.inventory.base-url", () -> base);
        r.add("clients.notification.base-url", () -> base);
        r.add("clients.tracking.base-url", () -> base);
    }

    @LocalServerPort
    int port;

    @BeforeEach
    void stubHappyPath() {
        wiremock.resetAll();
        wiremock.stubFor(post("/inventory/reservations").willReturn(okJson("{\"reserved\":true}")));
        wiremock.stubFor(post("/payments").willReturn(okJson("{\"status\":\"APPROVED\"}")));
        wiremock.stubFor(post("/notifications").willReturn(aResponse().withStatus(202)));
    }

    private RestClient app() {
        return RestClient.builder().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void postOrderConfirmsEndToEnd() {
        String body = app().post().uri("/orders")
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"sku\":\"SKU-1\",\"quantity\":2,\"amount\":19.90,\"currency\":\"BRL\"}")
            .retrieve().body(String.class);

        assertThat(body).contains("\"status\":\"CONFIRMED\"");
    }

    @Test
    void prometheusEndpointExposesResilienceMetrics() {
        String metrics = app().get().uri("/actuator/prometheus")
            .retrieve().body(String.class);

        assertThat(metrics)
            .contains("resilience4j_circuitbreaker_state")
            .contains("http_server_requests");
    }
}
