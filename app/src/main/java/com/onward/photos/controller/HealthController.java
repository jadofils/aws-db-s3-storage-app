package com.onward.photos.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checked by the load balancer every 15 seconds. It deliberately does not test the database:
 * during an RDS Multi-AZ failover every container would fail at once, and the load balancer would
 * have nothing healthy to send traffic to.
 */
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
