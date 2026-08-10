package com.example.orders.config;

import com.example.orders.client.InventoryClient;
import com.example.orders.client.NotificationClient;
import com.example.orders.client.PaymentClient;
import com.example.orders.client.TrackingClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

import java.net.http.HttpClient;
import java.util.Map;

@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = "payment", types = PaymentClient.class)
@ImportHttpServices(group = "inventory", types = InventoryClient.class)
@ImportHttpServices(group = "notification", types = NotificationClient.class)
@ImportHttpServices(group = "tracking", types = TrackingClient.class)
public class HttpClientsConfig {

    /**
     * Configura o RestClient de cada grupo:
     *  - baseUrl vinda das ClientsProperties (mesmas chaves clients.* do application.yml)
     *  - força HTTP/1.1 no JDK HttpClient: a negociação de upgrade p/ HTTP/2 do JDK
     *    HttpClient não é compatível com servidores HTTP/1.1 puros como o WireMock.
     */
    @Bean
    RestClientHttpServiceGroupConfigurer clientsGroupConfigurer(ClientsProperties properties) {
        // JDK HttpClient é thread-safe e reutilizável entre os grupos.
        HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);

        Map<String, String> baseUrls = Map.of(
            "payment", properties.getPayment().getBaseUrl(),
            "inventory", properties.getInventory().getBaseUrl(),
            "notification", properties.getNotification().getBaseUrl(),
            "tracking", properties.getTracking().getBaseUrl()
        );

        return groups -> groups.forEachClient((group, builder) -> {
            builder.requestFactory(requestFactory);
            String baseUrl = baseUrls.get(group.name());
            if (baseUrl != null) {
                builder.baseUrl(baseUrl);
            }
        });
    }
}
