package com.example.orders.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "clients")
public class ClientsProperties {

    private Client payment = new Client();
    private Client inventory = new Client();
    private Client notification = new Client();
    private Client tracking = new Client();

    @Getter
    @Setter
    public static class Client {
        private String baseUrl;
    }
}
