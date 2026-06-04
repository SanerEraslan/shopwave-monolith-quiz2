package com.shopwave.service;

import com.shopwave.domain.Order;
import com.shopwave.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * LAB-6: Siparişi stok rezervasyonundan önce ayrı transaction'da kaydeder.
 * Böylece inventory HTTP çağrısı başarısız olsa bile sipariş kalıcı olur (partial failure).
 */
@Service
@RequiredArgsConstructor
public class OrderPersistenceService {

    private final OrderRepository orderRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Order saveCommitted(Order order) {
        return orderRepository.save(order);
    }
}
