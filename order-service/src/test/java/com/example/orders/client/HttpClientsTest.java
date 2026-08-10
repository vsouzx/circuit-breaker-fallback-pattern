package com.example.orders.client;

import com.example.orders.client.dto.*;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class HttpClientsTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    static WireMockServer server;

    @BeforeAll
    static void start() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
    }

    @AfterAll
    static void stop() {
        server.stop();
    }

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry r) {
        String base = "http://localhost:" + server.port();
        r.add("clients.payment.base-url", () -> base);
        r.add("clients.inventory.base-url", () -> base);
        r.add("clients.notification.base-url", () -> base);
        r.add("clients.tracking.base-url", () -> base);
    }

    @AfterEach
    void reset() {
        server.resetAll();
    }

    @Autowired
    PaymentClient paymentClient;
    @Autowired
    InventoryClient inventoryClient;
    @Autowired
    TrackingClient trackingClient;
    @Autowired
    NotificationClient notificationClient;

    @Test
    void paymentClientPostsToPayments() {
        server.stubFor(post("/payments")
            .willReturn(okJson("{\"status\":\"APPROVED\"}")));

        PaymentResponse res = paymentClient.charge(
            new PaymentRequest("ORD-1", new BigDecimal("10.00"), "BRL"));

        assertThat(res.status()).isEqualTo("APPROVED");
        server.verify(postRequestedFor(urlEqualTo("/payments")));
    }

    @Test
    void inventoryClientPostsToReservations() {
        server.stubFor(post("/inventory/reservations")
            .willReturn(okJson("{\"reserved\":true}")));

        InventoryReservationResponse res = inventoryClient.reserve(
            new InventoryReservationRequest("SKU-1", 2, "ORD-1"));

        assertThat(res.reserved()).isTrue();
    }

    @Test
    void trackingClientGetsByPathVariable() {
        server.stubFor(get(urlPathMatching("/tracking/.*"))
            .willReturn(okJson("{\"orderPublicId\":\"ORD-1\",\"carrier\":\"ACME\","
                + "\"trackingCode\":\"XYZ\",\"state\":\"IN_TRANSIT\"}")));

        TrackingResponse res = trackingClient.track("ORD-1");

        assertThat(res.state()).isEqualTo("IN_TRANSIT");
        server.verify(getRequestedFor(urlEqualTo("/tracking/ORD-1")));
    }

    @Test
    void notificationClientPostsToNotifications() {
        server.stubFor(post("/notifications").willReturn(aResponse().withStatus(202)));

        notificationClient.notify(new NotificationRequest("ORD-1", "EMAIL", "created"));

        server.verify(postRequestedFor(urlEqualTo("/notifications")));
    }
}
