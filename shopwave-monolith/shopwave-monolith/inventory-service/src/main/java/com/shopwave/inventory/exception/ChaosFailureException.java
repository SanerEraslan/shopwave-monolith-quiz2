package com.shopwave.inventory.exception;

/** LAB-6: yapay ağ/sunucu hatası simülasyonu */
public class ChaosFailureException extends RuntimeException {
    public ChaosFailureException() {
        super("Simulated inventory service failure (chaos mode)");
    }
}
