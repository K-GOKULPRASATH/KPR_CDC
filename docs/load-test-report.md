# KPR-PIP Load Test Report

- **Generated At (UTC):** `2026-12-04T11:00:50.671320200Z`
- **Runner:** `tools/load-test/LoadTestRunner.java` (Java 21.0.13.1 `java.net.http.HttpClient`)
- **OS / Arch:** `Windows 11 / amd64`

## Scenario: backend (:8081) - Bypass Health Baseline

- **Target:** `GET http://localhost:8081/actuator/health`
- **Configuration:** `requests=200`, `concurrency=20`, `warmup=10`
- **Window (UTC):** `2026-12-04T11:00:50.181899600Z` -> `2026-12-04T11:00:50.671320200Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 200 |
| Elapsed Wall Time | 487.27 ms |
| Throughput | 410.45 req/s |
| Latency min / p50 / p95 / p99 / max | 20.46 / 47.02 / 67.85 / 72.10 / 79.88 ms |
| HTTP 2xx | 200 |
| HTTP 401 | 0 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{200=200}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

## Scenario: backend (:8081) - Strict Auth Burst (POST /api/v1/auth/login)

- **Target:** `POST http://localhost:8081/api/v1/auth/login`
- **Configuration:** `requests=60`, `concurrency=15`, `warmup=0`
- **Window (UTC):** `2026-12-04T11:00:52.172523100Z` -> `2026-12-04T11:00:52.773991100Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 60 |
| Elapsed Wall Time | 598.94 ms |
| Throughput | 100.18 req/s |
| Latency min / p50 / p95 / p99 / max | 4.26 / 8.38 / 563.08 / 563.21 / 563.21 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 20 |
| HTTP 403 | 0 |
| HTTP 429 | 40 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=20, 429=40}` |

**Thresholds:** `max5xx=0`, `min429=38`, `max429=40`

## Scenario: backend (:8081) - Multi-Client Isolation (Rotating X-Forwarded-For)

- **Target:** `POST http://localhost:8081/api/v1/auth/login`
- **Configuration:** `requests=50`, `concurrency=10`, `warmup=0`, `xForwardedForMode=rotating`
- **Window (UTC):** `2026-12-04T11:00:54.256498Z` -> `2026-12-04T11:00:54.546267500Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 50 |
| Elapsed Wall Time | 286.97 ms |
| Throughput | 174.23 req/s |
| Latency min / p50 / p95 / p99 / max | 10.27 / 12.88 / 209.65 / 209.67 / 209.67 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 50 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=50}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=1000.00`, `max429=0`

## Scenario: aptitude-service (:8082) - Bypass Health Baseline

- **Target:** `GET http://localhost:8082/actuator/health`
- **Configuration:** `requests=200`, `concurrency=20`, `warmup=10`
- **Window (UTC):** `2026-12-04T11:01:57.766924900Z` -> `2026-12-04T11:01:58.300981900Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 200 |
| Elapsed Wall Time | 529.28 ms |
| Throughput | 377.87 req/s |
| Latency min / p50 / p95 / p99 / max | 32.12 / 50.43 / 65.25 / 71.41 / 75.36 ms |
| HTTP 2xx | 200 |
| HTTP 401 | 0 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{200=200}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

## Scenario: aptitude-service (:8082) - Strict Endpoint Burst (POST /api/v1/aptitude/tests/00000000-0000-0000-0000-000000000001/attempts/start)

- **Target:** `POST http://localhost:8082/api/v1/aptitude/tests/00000000-0000-0000-0000-000000000001/attempts/start`
- **Configuration:** `requests=60`, `concurrency=15`, `warmup=0`
- **Window (UTC):** `2026-12-04T11:01:59.838582500Z` -> `2026-12-04T11:02:00.186056100Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 60 |
| Elapsed Wall Time | 345.55 ms |
| Throughput | 173.63 req/s |
| Latency min / p50 / p95 / p99 / max | 5.96 / 8.53 / 314.95 / 315.10 / 315.10 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 30 |
| HTTP 403 | 0 |
| HTTP 429 | 30 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=30, 429=30}` |

**Thresholds:** `max5xx=0`, `min429=28`, `max429=30`

## Scenario: aptitude-service (:8082) - Multi-Client Isolation (Rotating X-Forwarded-For)

- **Target:** `GET http://localhost:8082/api/v1/aptitude/tests`
- **Configuration:** `requests=50`, `concurrency=10`, `warmup=0`, `xForwardedForMode=rotating`
- **Window (UTC):** `2026-12-04T11:02:01.706383Z` -> `2026-12-04T11:02:01.977357900Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 50 |
| Elapsed Wall Time | 269.35 ms |
| Throughput | 185.63 req/s |
| Latency min / p50 / p95 / p99 / max | 4.06 / 5.56 / 225.27 / 225.32 / 225.32 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 50 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=50}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

## Scenario: compiler-service (:8083) - Bypass Health Baseline

- **Target:** `GET http://localhost:8083/actuator/health`
- **Configuration:** `requests=200`, `concurrency=20`, `warmup=10`
- **Window (UTC):** `2026-12-04T11:02:20.106537200Z` -> `2026-12-04T11:02:20.961229Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 200 |
| Elapsed Wall Time | 849.92 ms |
| Throughput | 235.32 req/s |
| Latency min / p50 / p95 / p99 / max | 46.80 / 74.70 / 134.24 / 150.40 / 162.27 ms |
| HTTP 2xx | 200 |
| HTTP 401 | 0 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{200=200}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

## Scenario: compiler-service (:8083) - Strict Endpoint Burst (POST /api/v1/compiler/problems/00000000-0000-0000-0000-000000000001/run)

- **Target:** `POST http://localhost:8083/api/v1/compiler/problems/00000000-0000-0000-0000-000000000001/run`
- **Configuration:** `requests=50`, `concurrency=15`, `warmup=0`
- **Window (UTC):** `2026-12-04T11:02:23.343433700Z` -> `2026-12-04T11:02:23.717750300Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 50 |
| Elapsed Wall Time | 372.23 ms |
| Throughput | 134.33 req/s |
| Latency min / p50 / p95 / p99 / max | 4.05 / 9.93 / 340.01 / 340.13 / 340.13 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 15 |
| HTTP 403 | 0 |
| HTTP 429 | 35 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=15, 429=35}` |

**Thresholds:** `max5xx=0`, `min429=33`, `max429=35`

## Scenario: compiler-service (:8083) - Multi-Client Isolation (Rotating X-Forwarded-For)

- **Target:** `GET http://localhost:8083/api/v1/compiler/problems`
- **Configuration:** `requests=50`, `concurrency=10`, `warmup=0`, `xForwardedForMode=rotating`
- **Window (UTC):** `2026-12-04T11:02:25.712997400Z` -> `2026-12-04T11:02:26.081696Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 50 |
| Elapsed Wall Time | 365.11 ms |
| Throughput | 136.94 req/s |
| Latency min / p50 / p95 / p99 / max | 4.67 / 10.46 / 281.10 / 281.15 / 281.15 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 50 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=50}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

## Scenario: analytics-service (:8084) - Bypass Health Baseline

- **Target:** `GET http://localhost:8084/actuator/health`
- **Configuration:** `requests=200`, `concurrency=20`, `warmup=10`
- **Window (UTC):** `2026-12-04T11:02:48.711949700Z` -> `2026-12-04T11:02:49.278467700Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 200 |
| Elapsed Wall Time | 563.81 ms |
| Throughput | 354.73 req/s |
| Latency min / p50 / p95 / p99 / max | 33.99 / 53.12 / 81.25 / 92.19 / 99.30 ms |
| HTTP 2xx | 200 |
| HTTP 401 | 0 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{200=200}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

## Scenario: analytics-service (:8084) - Strict Endpoint Burst (GET /api/v1/analytics/exports/readiness.csv)

- **Target:** `GET http://localhost:8084/api/v1/analytics/exports/readiness.csv`
- **Configuration:** `requests=40`, `concurrency=10`, `warmup=0`
- **Window (UTC):** `2026-12-04T11:02:51.065896600Z` -> `2026-12-04T11:02:51.335381100Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 40 |
| Elapsed Wall Time | 268.05 ms |
| Throughput | 149.22 req/s |
| Latency min / p50 / p95 / p99 / max | 3.94 / 7.56 / 234.00 / 234.09 / 234.09 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 10 |
| HTTP 403 | 0 |
| HTTP 429 | 30 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=10, 429=30}` |

**Thresholds:** `max5xx=0`, `min429=28`, `max429=30`

## Scenario: analytics-service (:8084) - Multi-Client Isolation (Rotating X-Forwarded-For)

- **Target:** `GET http://localhost:8084/api/v1/analytics/overview`
- **Configuration:** `requests=50`, `concurrency=10`, `warmup=0`, `xForwardedForMode=rotating`
- **Window (UTC):** `2026-12-04T11:02:53.095295300Z` -> `2026-12-04T11:02:53.413293100Z`
- **Verdict:** **PASS**

| Metric | Value |
| :--- | :--- |
| Total Requests | 50 |
| Elapsed Wall Time | 315.85 ms |
| Throughput | 158.30 req/s |
| Latency min / p50 / p95 / p99 / max | 6.90 / 9.02 / 255.69 / 255.72 / 255.72 ms |
| HTTP 2xx | 0 |
| HTTP 401 | 50 |
| HTTP 403 | 0 |
| HTTP 429 | 0 |
| HTTP 5xx | 0 |
| HTTP Other | 0 |
| Connection Errors | 0 |
| Exact Status Codes | `{401=50}` |

**Thresholds:** `max5xx=0`, `maxP95Ms=500.00`, `max429=0`

