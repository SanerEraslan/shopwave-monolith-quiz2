package com.shopwave.inventory.service;

import com.shopwave.inventory.config.ChaosConfig;
import com.shopwave.inventory.domain.Inventory;
import com.shopwave.inventory.dto.InventoryDto;
import com.shopwave.inventory.exception.ChaosFailureException;
import com.shopwave.inventory.exception.InsufficientStockException;
import com.shopwave.inventory.exception.NotFoundException;
import com.shopwave.inventory.repository.InventoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ChaosConfig chaosConfig;

    private void applyChaos() {
        chaosConfig.applyDelay();
        if (chaosConfig.consumeFailure()) {
            throw new ChaosFailureException();
        }
    }

    @Transactional(readOnly = true)
    public InventoryDto getByProductId(Long productId) {
        applyChaos();
        return toDto(find(productId));
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getAll() {
        return inventoryRepository.findAll().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryDto> getLowStock(int threshold) {
        applyChaos();
        return inventoryRepository.findLowStock(threshold).stream().map(this::toDto).toList();
    }

    @Transactional
    public InventoryDto initialize(Long productId, int quantity) {
        applyChaos();
        if (inventoryRepository.findByProductId(productId).isPresent()) {
            throw new IllegalArgumentException("Inventory already exists for product: " + productId);
        }
        Inventory inv = Inventory.builder()
                .productId(productId)
                .quantity(quantity)
                .reserved(0)
                .build();
        return toDto(inventoryRepository.save(inv));
    }

    @Transactional
    public InventoryDto reserve(Long productId, int quantity) {
        applyChaos();
        Inventory inv = findWithLock(productId);
        if (!inv.canReserve(quantity)) {
            throw new InsufficientStockException(productId, inv.availableQuantity(), quantity);
        }
        inv.reserve(quantity);
        inventoryRepository.save(inv);
        log.info("Stock reserved productId={} qty={} available={}", productId, quantity, inv.availableQuantity());
        return toDto(inv);
    }

    @Transactional
    public InventoryDto release(Long productId, int quantity) {
        applyChaos();
        Inventory inv = findWithLock(productId);
        inv.release(quantity);
        inventoryRepository.save(inv);
        log.info("Stock released productId={} qty={}", productId, quantity);
        return toDto(inv);
    }

    @Transactional
    public InventoryDto deduct(Long productId, int quantity) {
        applyChaos();
        Inventory inv = findWithLock(productId);
        inv.deduct(quantity);
        inventoryRepository.save(inv);
        return toDto(inv);
    }

    @Transactional
    public InventoryDto addStock(Long productId, int quantity) {
        applyChaos();
        Inventory inv = findWithLock(productId);
        inv.setQuantity(inv.getQuantity() + quantity);
        inventoryRepository.save(inv);
        log.info("Stock added productId={} qty={} total={}", productId, quantity, inv.getQuantity());
        return toDto(inv);
    }

    private Inventory find(Long productId) {
        return inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new NotFoundException("Inventory not found for product: " + productId));
    }

    private Inventory findWithLock(Long productId) {
        return inventoryRepository.findByProductIdWithLock(productId)
                .orElseThrow(() -> new NotFoundException("Inventory not found: " + productId));
    }

    private InventoryDto toDto(Inventory inv) {
        return InventoryDto.builder()
                .id(inv.getId())
                .productId(inv.getProductId())
                .quantity(inv.getQuantity())
                .reserved(inv.getReserved())
                .availableQuantity(inv.availableQuantity())
                .updatedAt(inv.getUpdatedAt())
                .build();
    }
}
