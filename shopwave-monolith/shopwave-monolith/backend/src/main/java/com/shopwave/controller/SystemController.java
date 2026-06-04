package com.shopwave.controller;

import com.shopwave.client.InventoryClient;
import com.shopwave.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class SystemController {

    private final AuditService auditService;
    private final InventoryClient inventoryClient;

    @Value("${shopwave.inventory.base-url:http://localhost:8081}")
    private String inventoryBaseUrl;

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("service", "shopwave-monolith");
        body.put("timestamp", Instant.now().toString());
        body.put("inventoryServiceUrl", inventoryBaseUrl);
        try {
            inventoryClient.listAll();
            body.put("inventoryService", "REACHABLE");
        } catch (Exception ex) {
            body.put("inventoryService", "UNREACHABLE");
            body.put("inventoryError", ex.getMessage());
        }
        return body;
    }

    @GetMapping("/api/v1/audit")
    public Object recentAuditLogs() {
        return auditService.getRecent();
    }

    @GetMapping("/api/v1/audit/{aggregate}/{id}")
    public Object auditByAggregate(@PathVariable String aggregate,
                                    @PathVariable Long id) {
        return auditService.getByAggregate(aggregate, id);
    }
}
