package com.shopwave.inventory.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * LAB-6: ağ gecikmesi ve hata senaryolarını gözlemlemek için runtime kaos ayarları.
 */
@Component
@ConfigurationProperties(prefix = "shopwave.chaos")
@Getter @Setter
public class ChaosConfig {

    private volatile int delayMs;
    private final AtomicBoolean failNext = new AtomicBoolean(false);
    private final AtomicInteger failRemaining = new AtomicInteger(0);

    public void setFailNext(boolean enabled) {
        failNext.set(enabled);
        if (enabled) {
            failRemaining.set(1);
        }
    }

    public boolean isFailNext() {
        return failRemaining.get() > 0 || failNext.get();
    }

    public boolean consumeFailure() {
        if (failRemaining.get() > 0) {
            failRemaining.decrementAndGet();
            return true;
        }
        return failNext.getAndSet(false);
    }

    public void applyDelay() {
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
