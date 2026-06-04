package com.shopwave.service;

import com.shopwave.client.InventoryClient;
import com.shopwave.client.InventoryDto;
import com.shopwave.exception.InsufficientStockException;
import com.shopwave.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * LAB-6: Stok işlemleri artık ayrı inventory-service'e HTTP (RestClient) ile delegedir.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryClient inventoryClient;
    private final AuditService    auditService;

    public InventoryDto getByProductId(Long productId) {
        return inventoryClient.getByProductId(productId);
    }

    public List<InventoryDto> getLowStock(int threshold) {
        return inventoryClient.getLowStock(threshold);
    }

    public void reserve(Long productId, int quantity) {
        inventoryClient.reserve(productId, quantity);
        auditService.log("STOCK_RESERVED", "Inventory", productId, "qty=" + quantity);
        log.info("Stock reserved via HTTP productId={} qty={}", productId, quantity);
    }

    public void release(Long productId, int quantity) {
        inventoryClient.release(productId, quantity);
        auditService.log("STOCK_RELEASED", "Inventory", productId, "qty=" + quantity);
        log.info("Stock released via HTTP productId={} qty={}", productId, quantity);
    }

    public void deduct(Long productId, int quantity) {
        inventoryClient.deduct(productId, quantity);
        auditService.log("STOCK_DEDUCTED", "Inventory", productId, "qty=" + quantity);
    }

    public void addStock(Long productId, int quantity) {
        inventoryClient.addStock(productId, quantity);
        auditService.log("STOCK_ADDED", "Inventory", productId, "added=" + quantity);
        log.info("Stock added via HTTP productId={} qty={}", productId, quantity);
    }

    public void initializeForProduct(Long productId, int quantity) {
        inventoryClient.initialize(productId, quantity);
        auditService.log("STOCK_INITIALIZED", "Inventory", productId, "qty=" + quantity);
    }

    public Integer getAvailableStock(Long productId) {
        try {
            return inventoryClient.getByProductId(productId).getAvailableQuantity();
        } catch (NotFoundException ex) {
            return null;
        }
    }
}
