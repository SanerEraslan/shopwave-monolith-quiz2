package com.shopwave.exception;

/** LAB-6: inventory-service'e HTTP çağrısı başarısız (timeout, ağ, 5xx) */
public class InventoryServiceException extends RuntimeException {
    public InventoryServiceException(String message) {
        super(message);
    }

    public InventoryServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
