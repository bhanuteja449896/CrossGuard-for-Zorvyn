# Zorvyn CrossGuard

Cross-border payment validation service for FEMA/RBI compliance. Built for Zorvyn Fintech.

## What it does

- Validates cross-border payments against Indian regulatory requirements
- Tracks LRS limits per PAN ($250K annual)
- Checks FATF grey/black list countries
- Validates RBI purpose codes
- All rules and limits are dynamically configurable without redeployment

## Tech Stack

- Java 21, Spring Boot 3.2.2 (WebFlux)
- PostgreSQL (R2DBC) - rules and limits
- MongoDB - audit logs
- Redis - caching
- Kafka - events

## Prerequisites

- Java 21
- Docker & Docker Compose
- Maven 3.9+ (or use included wrapper)

## Setup

```bash
# clone
git clone https://github.com/bhanuteja449896/CrossGuard-for-Zorvyn.git
cd CrossGuard-for-Zorvyn

# setup env
cp .env.example .env
# edit .env if needed

# start databases
docker-compose up -d postgres redis mongodb zookeeper kafka

# run app
./mvnw spring-boot:run
```

## Verify

```bash
curl http://localhost:8080/actuator/health
```

Open http://localhost:8080/swagger-ui.html for API docs.

## API

All endpoints need JWT auth except actuator and swagger.

### Validate Transaction

```
POST /api/v1/validate
Authorization: Bearer <token>

{
  "pan": "ABCDE1234F",
  "amountUsd": 10000,
  "destinationCountry": "US",
  "purposeCode": "P0001",
  "beneficiaryName": "John Doe",
  "beneficiaryAccount": "1234567890",
  "beneficiaryBank": "CITIUS33",
  "clientId": "ZORVYN001"
}
```

Response:
```json
{
  "transactionId": "txn_abc123",
  "status": "APPROVED",
  "riskScore": 0.15,
  "lrsRemaining": 190000,
  "violations": [],
  "timestamp": "2024-01-15T10:30:00Z"
}
```

### Get Limits

```
GET /api/v1/limits/{pan}
```

### Admin - Update Config

```
PUT /admin/configs/LRS_ANNUAL_LIMIT_USD
Authorization: Bearer <admin-token>

{"value": "300000"}
```

### Admin - Update Country Risk

```
PUT /admin/countries/XY
Authorization: Bearer <admin-token>

{
  "countryCode": "XY",
  "fatfStatus": "GREY",
  "riskScore": 0.65
}
```

## Configuration

Key environment variables (see `.env.example` for all):

| Variable | Description |
|----------|-------------|
| `POSTGRES_*` | Database connection |
| `REDIS_*` | Cache connection |
| `MONGO_*` | Audit log storage |
| `KAFKA_*` | Event streaming |
| `JWT_SECRET` | Auth token signing key (change in prod!) |

## Dynamic Rules

Rules are stored in PostgreSQL and cached in Redis. Update via admin API:

- LRS limit: `/admin/configs/LRS_ANNUAL_LIMIT_USD`
- Form A2 threshold: `/admin/configs/FORM_A2_THRESHOLD_USD`  
- Country risk: `/admin/countries/{code}`
- Purpose codes: `/admin/purpose-codes/{code}`

Cache auto-refreshes every 5 minutes or force with `POST /admin/cache/refresh`.

## Deploy to K8s

```bash
kubectl create namespace zorvyn
kubectl apply -f k8s/
```

HPA scales 3-20 pods based on CPU (70%) and requests/sec.

## Project Structure

```
src/main/java/com/bhanu/zorvyn/
├── config/         # Spring configs
├── controller/     # REST endpoints
├── domain/         # JPA entities
├── dto/            # Request/Response objects
├── repository/     # Data access
├── security/       # JWT auth
└── service/        # Business logic
```

## Tests

```bash
./mvnw test
```

