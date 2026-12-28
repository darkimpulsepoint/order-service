# order-service

Orders, order items and the item catalog. Each order response also contains the owner's data taken from
`user-service`.

## Endpoints

All endpoints require `Authorization: Bearer <access token>` issued by auth-service.

| Method | Path                                  | Who               | Description                                                                    |
|--------|---------------------------------------|-------------------|--------------------------------------------------------------------------------|
| POST   | `/api/v1/orders`                      | ADMIN, USER (own) | create order `{userEmail, items: [{itemId, quantity}]}`                        |
| GET    | `/api/v1/orders/{id}`                 | ADMIN, owner      | order with user                                                                |
| GET    | `/api/v1/orders`                      | ADMIN             | page; filters `createdFrom`, `createdTo` (ISO instant), `statuses=NEW,SHIPPED` |
| GET    | `/api/v1/users/{userId}/orders`       | ADMIN, owner      | page of the user's orders                                                      |
| PUT    | `/api/v1/orders/{id}`                 | ADMIN, owner      | replace items of a `NEW` order `{items}`                                       |
| PATCH  | `/api/v1/orders/{id}/status`          | ADMIN             | change status `{status}`                                                       |
| DELETE | `/api/v1/orders/{id}`                 | ADMIN, owner      | soft delete (`deleted = true`)                                                 |
| POST   | `/api/v1/items`                       | ADMIN             | create item `{name, price}`                                                    |
| GET    | `/api/v1/items`, `/api/v1/items/{id}` | any user          | catalog                                                                        |
| PUT    | `/api/v1/items/{id}`                  | ADMIN             | update item                                                                    |
| DELETE | `/api/v1/items/{id}`                  | ADMIN             | delete item that is not used in orders                                         |

Order response: `{"order": {...}, "user": {...}}`. `total_price` is calculated from item prices.

Statuses: `NEW -> PROCESSING -> SHIPPED -> DELIVERED`, or `CANCELLED`, or `PAYMENT_FAILED` until a successful
payment. Only `NEW` orders can change items,
`DELIVERED` and `CANCELLED` orders cannot change status.

Errors are returned as `ApiError`: `400` validation, `401` no or invalid token, `403` access denied,
`404` not found, `409` conflict, `503` user-service unavailable.

## Communication with user-service

Requires user-service with the `GET /api/v1/users/by-email?email=` endpoint (user-service branch
`feat/JAC-14-user-by-email`, ADMIN or the owner of the email).

- On creation the user is found by `userEmail` (`GET /api/v1/users/by-email`), other responses load the user
  by the stored `user_id`.
- The caller's token is forwarded, so user-service applies the caller's permissions: a USER can create
  orders only for their own email.
- Calls are protected by the Resilience4j circuit breaker `userService` (opens at 50% failures of the last
  10 calls, at least 5 calls; stays open 10 s). While user-service is unavailable creating an order returns
  `503`, reading returns the order with `"user": null`. `404`/`403` answers do not count as failures.

## Health probes

`/actuator/health/liveness` and `/actuator/health/readiness` (Spring Boot Actuator) are public, no token is needed. Readiness also checks the database (`db`). Kubernetes uses them as liveness and readiness probes, the manifests are in the `k8s` repository.

## Run

```bash
cp .env.example .env   # fill JWT_SECRET, the same as in user-service and auth-service
docker compose up --build
```

Locally (`local` profile) PostgreSQL is expected on `localhost:5434`, database `order_service`;
user-service on `USER_SERVICE_URL` (default `http://localhost:8080`).

## Tests

Unit tests for the service layer, integration tests with Testcontainers (PostgreSQL) and WireMock
(user-service). Docker is required: `./mvnw verify`.

## Payments

The service listens to the Kafka topic `create-payment` (`CREATE_PAYMENT` events of payment-service):

| Event                                             | Order `NEW` or `PAYMENT_FAILED` |
|---------------------------------------------------|---------------------------------|
| `SUCCESS`, the amount equals `total_price`        | `PROCESSING`                    |
| `SUCCESS`, another amount                         | not changed, warning in the log |
| `FAILED`                                          | `PAYMENT_FAILED`                |

Orders in other statuses are not changed, so a repeated event is harmless. An event that cannot be processed
is retried 3 times and goes to `create-payment-dlt`.

Tokens are verified with the public key of auth-service (`JWT_JWK_SET_URI`).
