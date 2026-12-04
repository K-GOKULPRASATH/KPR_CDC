# KPR-PIP Standalone Load Test Runner

Zero-dependency Java 21 HTTP load-test CLI built on `java.net.http.HttpClient`, `ExecutorService`, and `CountDownLatch` for reproducible latency, throughput, and rate-limit (`429`) verification across all four KPR-PIP Spring Boot microservices (`:8081`–`:8084`).

## Prerequisites

- JDK 21+ (`java` / `javac` on `PATH`)
- No external tools (`k6`, `artillery`, `locust`, `jmeter`) or third-party JARs required.

## Quick Start (Run Directly From Repository Root)

```powershell
# Show CLI help
java tools/load-test/LoadTestRunner.java --help

# Compile check into a temporary directory (keeps tools/load-test/ clean of .class files)
javac -d "$env:TEMP\load-test-classes" tools/load-test/LoadTestRunner.java
```

## CLI Options

| Flag | Default | Description |
| :--- | :--- | :--- |
| `--url <url>` | *(required)* | Target HTTP or HTTPS URL |
| `--method <GET\|POST\|PUT\|PATCH\|DELETE>` | `GET` | HTTP method |
| `--requests <int>` | `200` | Measured request count |
| `--concurrency <int>` | `20` | Concurrent worker thread count |
| `--warmup <int>` | `10` | Warmup requests excluded from metrics |
| `--header "Key: Value"` | — | Repeatable HTTP header |
| `--body <json-string>` | — | Request body (defaults `Content-Type: application/json` if unset) |
| `--x-forwarded-for-mode <single\|rotating>` | *(none)* | Emit fixed (`198.51.100.10`) or rotating (`10.x.y.z`) `X-Forwarded-For` header |
| `--timeout-ms <long>` | `10000` | Connect and per-request timeout in milliseconds |
| `--max-p95-ms <double>` | — | Fail (exit `1`) if p95 latency exceeds threshold |
| `--max-5xx <long>` | `0` | Fail (exit `1`) if HTTP `5xx` responses exceed threshold |
| `--min-429 <long>` | — | Fail (exit `1`) if HTTP `429` count is below minimum |
| `--max-429 <long>` | — | Fail (exit `1`) if HTTP `429` count exceeds maximum |
| `--scenario <label>` | — | Optional scenario label for summary and report heading |
| `--out <path>` | — | Write report to Markdown (`.md`) or JSON (`.json`) |
| `--append` | `false` | Append scenario section to an existing Markdown `--out` report |
| `--help`, `-h` | — | Print CLI usage |

## Example Scenarios

```powershell
# 1. Health bypass baseline (auth-backend :8081)
java tools/load-test/LoadTestRunner.java `
  --scenario "auth-backend Health Baseline" `
  --url http://localhost:8081/actuator/health `
  --requests 200 --concurrency 20 --warmup 10 `
  --max-p95-ms 500 --max-5xx 0 --max-429 0 `
  --out docs/load-test-report.md

# 2. Strict auth endpoint burst (expects 429 rate-limit enforcement)
java tools/load-test/LoadTestRunner.java `
  --scenario "auth-backend Login Burst" `
  --url http://localhost:8081/api/v1/auth/login `
  --method POST `
  --body '{"email":"loadtest@kpriet.ac.in","password":"WrongPassword123!"}' `
  --requests 60 --concurrency 15 --warmup 0 `
  --min-429 35 --max-5xx 0 `
  --out docs/load-test-report.md --append

# 3. Multi-client isolation (requires RATE_LIMIT_TRUST_FORWARDED_HEADERS=true on target)
java tools/load-test/LoadTestRunner.java `
  --scenario "auth-backend Rotating X-Forwarded-For Isolation" `
  --url http://localhost:8081/api/v1/auth/login `
  --method POST `
  --body '{"email":"loadtest@kpriet.ac.in","password":"WrongPassword123!"}' `
  --x-forwarded-for-mode rotating `
  --requests 50 --concurrency 10 --warmup 0 `
  --max-429 0 --max-5xx 0 `
  --out docs/load-test-report.md --append
```

## Metrics & Exit Codes

- **Latency Percentiles:** Exact nearest-rank calculation (`min`, `p50`, `p95`, `p99`, `max` in milliseconds) from nanosecond `System.nanoTime()` request timings.
- **Status Breakdown:** Counts `2xx`, `401`, `403`, `429`, `5xx`, other HTTP codes, and connection errors.
- **Exit Codes:**
  - `0`: Run completed and all configured thresholds (`--max-5xx`, `--max-p95-ms`, `--min-429`, `--max-429`, zero connection errors) passed.
  - `1`: One or more thresholds failed or a runtime/connection error occurred.
  - `2`: Invalid CLI arguments.
