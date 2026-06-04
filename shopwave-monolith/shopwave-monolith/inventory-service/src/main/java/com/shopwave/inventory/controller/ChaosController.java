package com.shopwave.inventory.controller;

import com.shopwave.inventory.config.ChaosConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * LAB-6: timeout ve ağ hatası senaryolarını tetiklemek için yönetim uçları.
 */
@RestController
@RequestMapping("/api/v1/admin/chaos")
@RequiredArgsConstructor
public class ChaosController {

    private final ChaosConfig chaosConfig;

    @PostMapping("/delay")
    public Map<String, Object> setDelay(@RequestBody Map<String, Integer> body) {
        int ms = body.getOrDefault("delayMs", 0);
        chaosConfig.setDelayMs(ms);
        return Map.of("delayMs", ms, "message", "Next inventory operations will sleep " + ms + "ms");
    }

    @PostMapping("/fail-next")
    public Map<String, String> failNext() {
        chaosConfig.setFailNext(true);
        return Map.of("message", "Next inventory operation will fail with HTTP 503");
    }

    @PostMapping("/reset")
    public Map<String, String> reset() {
        chaosConfig.setDelayMs(0);
        chaosConfig.setFailNext(false);
        return Map.of("message", "Chaos settings cleared");
    }

    @GetMapping
    public Map<String, Object> status() {
        return Map.of(
                "delayMs", chaosConfig.getDelayMs(),
                "failNext", chaosConfig.isFailNext()
        );
    }
}
