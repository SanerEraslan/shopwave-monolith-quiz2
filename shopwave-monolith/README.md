# ShopWave — Monolith

Dağıtık Sistemler lab dersleri için hazırlanmış **başlangıç noktası**.  
E-ticaret temalı, tam çalışan bir monolitik uygulama.

> Proje dosyaları `shopwave-monolith/` alt klasöründedir. Komutları oradan çalıştırın.

## Stack

| Katman    | Teknoloji |
|-----------|-----------|
| Backend   | Spring Boot 3.2, Java 21, JPA, Flyway |
| Veritabanı| PostgreSQL 15 |
| Frontend  | React 18, TypeScript, Vite, Tailwind CSS |
| Infra     | Docker Compose |

## Başlatmak

```bash
cd shopwave-monolith
docker compose up --build
```

| Servis              | URL                                       |
|---------------------|-------------------------------------------|
| Frontend            | http://localhost:3000                     |
| Backend API         | http://localhost:8080/api/v1/products     |
| Inventory Service   | http://localhost:8081/api/v1/inventory    |
| Health (backend)    | http://localhost:8080/health              |
| Health (inventory)  | http://localhost:8081/health              |
| DB (monolith)       | localhost:5432 / shopwave                 |
| DB (inventory)      | localhost:5433 / shopwave_inventory       |

Eski tek-DB volume kullanıyorsanız LAB-6 migration için: `docker compose down -v` sonra tekrar `up --build`.

Detaylı API ve lab notları için: [shopwave-monolith/README.md](shopwave-monolith/README.md)
