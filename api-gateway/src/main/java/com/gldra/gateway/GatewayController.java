package com.gldra.gateway;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GatewayController {

    @GetMapping("/")
    public Map<String, String> status() {
        return Map.of(
                "service", "api-gateway",
                "status", "UP",
                "frontend", "http://localhost:4200",
                "eureka", "http://localhost:8761"
        );
    }
}
