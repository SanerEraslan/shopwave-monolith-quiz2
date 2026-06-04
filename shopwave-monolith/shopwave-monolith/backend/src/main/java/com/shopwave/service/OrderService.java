package com.shopwave.service;

import com.shopwave.domain.*;
import com.shopwave.domain.Order.OrderStatus;
import com.shopwave.dto.OrderDto;
import com.shopwave.dto.OrderDto.OrderItemDto;
import com.shopwave.dto.PlaceOrderRequest;
import com.shopwave.exception.InsufficientStockException;
import com.shopwave.exception.InventoryServiceException;
import com.shopwave.exception.InvalidOrderStateException;
import com.shopwave.exception.NotFoundException;
import com.shopwave.repository.CustomerRepository;
import com.shopwave.repository.OrderRepository;
import com.shopwave.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * OrderService — sipariş iş akışının kalbi.
 *
 * LAB-6 (Servis Ayrımı):
 *   Stok rezervasyonu inventory-service'e HTTP ile gider.
 *   Sipariş önce ayrı transaction'da kaydedilir; rezervasyon sonra yapılır.
 *   Rezervasyon başarısız olursa sipariş DB'de kalır → partial failure gözlemlenir.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository         orderRepository;
    private final CustomerRepository      customerRepository;
    private final ProductRepository       productRepository;
    private final InventoryService        inventoryService;
    private final AuditService            auditService;
    private final OrderPersistenceService orderPersistenceService;

    @Transactional(readOnly = true)
    public OrderDto getById(Long id) {
        Order order = orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
        return toDto(order);
    }

    @Transactional(readOnly = true)
    public OrderDto getByRef(String ref) {
        Order order = orderRepository.findByOrderRef(ref)
                .orElseThrow(() -> new NotFoundException("Order not found: " + ref));
        return toDto(order);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getByCustomer(Long customerId) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream().map(this::toDto).toList();
    }

    /**
     * Sipariş ver — LAB-6: atomik transaction yok.
     * 1) Sipariş kaydedilir (commit)
     * 2) Her kalem için HTTP ile stok rezerve edilir
     * Adım 2 başarısız olursa sipariş kalır (partial failure).
     */
    public OrderDto placeOrder(PlaceOrderRequest req) {
        Customer customer = customerRepository.findById(req.getCustomerId())
                .orElseThrow(() -> new NotFoundException("Customer not found: " + req.getCustomerId()));

        Order order = Order.builder()
                .orderRef(generateOrderRef())
                .customer(customer)
                .status(OrderStatus.PENDING)
                .shippingAddress(req.getShippingAddress())
                .items(new ArrayList<>())
                .build();

        for (PlaceOrderRequest.OrderItemRequest itemReq : req.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new NotFoundException("Product not found: " + itemReq.getProductId()));

            if (!product.isActive()) {
                throw new IllegalArgumentException("Product is not active: " + product.getSku());
            }

            OrderItem item = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(product.getPrice())
                    .build();
            order.getItems().add(item);
        }

        order.recalculateTotal();
        order = orderPersistenceService.saveCommitted(order);

        auditService.log("ORDER_PLACED", "Order", order.getId(),
                "ref=" + order.getOrderRef() + " total=" + order.getTotalAmount()
                + " items=" + order.getItems().size());

        List<String> reservationErrors = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            Long productId = item.getProduct().getId();
            int qty = item.getQuantity();
            try {
                inventoryService.reserve(productId, qty);
            } catch (InsufficientStockException ex) {
                reservationErrors.add("productId=" + productId + ": " + ex.getMessage());
                log.warn("Partial failure: order {} saved but stock not reserved for product {}",
                        order.getOrderRef(), productId);
            } catch (InventoryServiceException ex) {
                reservationErrors.add("productId=" + productId + ": inventory unreachable — " + ex.getMessage());
                log.warn("Partial failure: order {} saved but inventory unreachable for product {}",
                        order.getOrderRef(), productId);
            }
        }

        OrderDto dto = toDto(order);
        if (!reservationErrors.isEmpty()) {
            dto.setStockReservationStatus("PARTIAL");
            dto.setStockReservationErrors(reservationErrors);
            auditService.log("ORDER_PARTIAL_STOCK_FAILURE", "Order", order.getId(),
                    String.join("; ", reservationErrors));
            log.warn("Order {} placed with partial stock reservation: {}", order.getOrderRef(), reservationErrors);
        } else {
            dto.setStockReservationStatus("COMPLETE");
        }

        log.info("Order placed ref={} customerId={} total={} stockStatus={}",
                order.getOrderRef(), customer.getId(), order.getTotalAmount(), dto.getStockReservationStatus());

        return dto;
    }

    @Transactional
    public OrderDto confirm(Long id) {
        Order order = getOrderForUpdate(id);
        requireStatus(order, OrderStatus.PENDING);
        order.setStatus(OrderStatus.CONFIRMED);
        orderRepository.save(order);
        auditService.log("ORDER_CONFIRMED", "Order", id, "ref=" + order.getOrderRef());
        return toDto(order);
    }

    @Transactional
    public OrderDto ship(Long id) {
        Order order = getOrderForUpdate(id);
        requireStatus(order, OrderStatus.CONFIRMED);
        order.setStatus(OrderStatus.SHIPPED);
        orderRepository.save(order);
        auditService.log("ORDER_SHIPPED", "Order", id, null);
        return toDto(order);
    }

    @Transactional
    public OrderDto deliver(Long id) {
        Order order = getOrderForUpdate(id);
        requireStatus(order, OrderStatus.SHIPPED);
        order.setStatus(OrderStatus.DELIVERED);
        orderRepository.save(order);

        for (OrderItem item : order.getItems()) {
            inventoryService.deduct(item.getProduct().getId(), item.getQuantity());
        }

        auditService.log("ORDER_DELIVERED", "Order", id, null);
        return toDto(order);
    }

    @Transactional
    public OrderDto cancel(Long id) {
        Order order = getOrderForUpdate(id);
        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new InvalidOrderStateException("Cannot cancel order in status: " + order.getStatus());
        }

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        for (OrderItem item : order.getItems()) {
            try {
                inventoryService.release(item.getProduct().getId(), item.getQuantity());
            } catch (InventoryServiceException ex) {
                log.warn("Cancel: could not release stock for product {} — {}", item.getProduct().getId(), ex.getMessage());
            }
        }

        auditService.log("ORDER_CANCELLED", "Order", id, null);
        log.info("Order cancelled ref={}", order.getOrderRef());
        return toDto(order);
    }

    private Order getOrderForUpdate(Long id) {
        return orderRepository.findByIdWithItems(id)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    private void requireStatus(Order order, OrderStatus expected) {
        if (order.getStatus() != expected) {
            throw new InvalidOrderStateException(
                "Expected status %s but was %s".formatted(expected, order.getStatus()));
        }
    }

    private String generateOrderRef() {
        return "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    OrderDto toDto(Order o) {
        List<OrderItemDto> items = o.getItems() == null ? List.of() :
            o.getItems().stream().map(i -> OrderItemDto.builder()
                .productId(i.getProduct().getId())
                .sku(i.getProduct().getSku())
                .productName(i.getProduct().getName())
                .quantity(i.getQuantity())
                .unitPrice(i.getUnitPrice())
                .lineTotal(i.lineTotal())
                .build()).toList();

        return OrderDto.builder()
                .id(o.getId())
                .orderRef(o.getOrderRef())
                .customerId(o.getCustomer().getId())
                .customerName(o.getCustomer().getFullName())
                .status(o.getStatus())
                .totalAmount(o.getTotalAmount())
                .shippingAddress(o.getShippingAddress())
                .items(items)
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .build();
    }
}
