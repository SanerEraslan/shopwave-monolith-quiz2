package com.shopwave.inventory.controller;

import com.shopwave.inventory.dto.InventoryDto;
import com.shopwave.inventory.dto.QuantityRequest;
import com.shopwave.inventory.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping
    public List<InventoryDto> listAll() {
        return inventoryService.getAll();
    }

    @GetMapping("/products/{productId}")
    public InventoryDto getByProduct(@PathVariable Long productId) {
        return inventoryService.getByProductId(productId);
    }

    @GetMapping("/low-stock")
    public List<InventoryDto> lowStock(@RequestParam(defaultValue = "10") int threshold) {
        return inventoryService.getLowStock(threshold);
    }

    @PostMapping("/products/{productId}/initialize")
    public InventoryDto initialize(@PathVariable Long productId,
                                   @Valid @RequestBody QuantityRequest body) {
        return inventoryService.initialize(productId, body.getQuantity());
    }

    @PostMapping("/products/{productId}/reserve")
    public InventoryDto reserve(@PathVariable Long productId,
                                  @Valid @RequestBody QuantityRequest body) {
        return inventoryService.reserve(productId, body.getQuantity());
    }

    @PostMapping("/products/{productId}/release")
    public InventoryDto release(@PathVariable Long productId,
                                @Valid @RequestBody QuantityRequest body) {
        return inventoryService.release(productId, body.getQuantity());
    }

    @PostMapping("/products/{productId}/deduct")
    public InventoryDto deduct(@PathVariable Long productId,
                               @Valid @RequestBody QuantityRequest body) {
        return inventoryService.deduct(productId, body.getQuantity());
    }

    @PostMapping("/products/{productId}/add")
    public Map<String, String> addStock(@PathVariable Long productId,
                                        @Valid @RequestBody QuantityRequest body) {
        inventoryService.addStock(productId, body.getQuantity());
        return Map.of("message", "Stock added");
    }
}
