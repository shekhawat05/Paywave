package com.paywave.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Single front door on port 8080. Clients never call the services directly.
 * Responsibilities: routing (via Eureka), JWT check, identity headers, correlation id.
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
