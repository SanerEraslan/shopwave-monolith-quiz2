package com.shopwave.client;

import com.shopwave.exception.InsufficientStockException;
import com.shopwave.exception.InventoryServiceException;
import com.shopwave.exception.NotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class InventoryClient {

    private final RestClient restClient;

    public InventoryClient(
            @Value("${shopwave.inventory.base-url:http://localhost:8081}") String baseUrl,
            @Value("${shopwave.inventory.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${shopwave.inventory.read-timeout-ms:3000}") int readTimeoutMs) {

        String normalized = baseUrl.replaceAll("/$", "");
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        this.restClient = RestClient.builder()
                .baseUrl(normalized)
                .requestFactory(factory)
                .build();

        log.info("InventoryClient baseUrl={} connectTimeoutMs={} readTimeoutMs={}",
                normalized, connectTimeoutMs, readTimeoutMs);
    }

    public InventoryDto getByProductId(Long productId) {
        return execute(() -> restClient.get()
                .uri("/api/v1/inventory/products/{id}", productId)
                .retrieve()
                .body(InventoryDto.class));
    }

    public List<InventoryDto> listAll() {
        InventoryDto[] arr = execute(() -> restClient.get()
                .uri("/api/v1/inventory")
                .retrieve()
                .body(InventoryDto[].class));
        return arr == null ? List.of() : Arrays.asList(arr);
    }

    public List<InventoryDto> getLowStock(int threshold) {
        InventoryDto[] arr = execute(() -> restClient.get()
                .uri("/api/v1/inventory/low-stock?threshold={t}", threshold)
                .retrieve()
                .body(InventoryDto[].class));
        return arr == null ? List.of() : Arrays.asList(arr);
    }

    public void initialize(Long productId, int quantity) {
        post("/api/v1/inventory/products/{id}/initialize", productId, quantity);
    }

    public void reserve(Long productId, int quantity) {
        post("/api/v1/inventory/products/{id}/reserve", productId, quantity);
    }

    public void release(Long productId, int quantity) {
        post("/api/v1/inventory/products/{id}/release", productId, quantity);
    }

    public void deduct(Long productId, int quantity) {
        post("/api/v1/inventory/products/{id}/deduct", productId, quantity);
    }

    public void addStock(Long productId, int quantity) {
        post("/api/v1/inventory/products/{id}/add", productId, quantity);
    }

    private void post(String path, Long productId, int quantity) {
        execute(() -> {
            restClient.post()
                    .uri(path, productId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("quantity", quantity))
                    .retrieve()
                    .toBodilessEntity();
            return null;
        });
    }

    private <T> T execute(java.util.function.Supplier<T> call) {
        try {
            return call.get();
        } catch (ResourceAccessException ex) {
            throw new InventoryServiceException(
                    "Inventory service unreachable (timeout or network error): " + ex.getMessage(), ex);
        } catch (RestClientResponseException ex) {
            throw mapResponseException(ex);
        } catch (RuntimeException ex) {
            if (ex.getCause() instanceof ResourceAccessException rae) {
                throw new InventoryServiceException(
                        "Inventory service unreachable (timeout or network error): " + rae.getMessage(), rae);
            }
            throw ex;
        }
    }

    private RuntimeException mapResponseException(RestClientResponseException ex) {
        int code = ex.getStatusCode().value();
        String detail = ex.getResponseBodyAsString();
        log.warn("Inventory HTTP {} — {}", code, detail);

        if (code == 404) {
            return new NotFoundException("Inventory not found");
        }
        if (code == 409) {
            return new InsufficientStockException(-1L, 0, 0);
        }
        if (code >= 500) {
            return new InventoryServiceException("Inventory service error: HTTP " + code);
        }
        return new InventoryServiceException("Inventory service error: HTTP " + code);
    }
}
