import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/**
 * Standalone, zero-dependency Java 21 HTTP load-test CLI for KPR-PIP services.
 *
 * <p>Run directly from source:
 * {@code java tools/load-test/LoadTestRunner.java --url http://localhost:8081/actuator/health}
 */
public class LoadTestRunner {

    private static final Set<String> ALLOWED_METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE");
    private static final DateTimeFormatter ISO_UTC =
            DateTimeFormatter.ISO_INSTANT.withZone(ZoneOffset.UTC);

    public static void main(String[] args) {
        int exitCode = run(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    private static int run(String[] args) {
        Config config;
        try {
            Optional<Config> parsed = parseArgs(args);
            if (parsed.isEmpty()) {
                printUsage();
                return 0;
            }
            config = parsed.get();
        } catch (IllegalArgumentException ex) {
            System.err.println("Argument error: " + ex.getMessage());
            System.err.println("Use --help to see supported options.");
            return 2;
        }

        try {
            LoadTestResult result = executeLoadTest(config);
            List<String> failures = evaluateThresholds(config, result);

            String consoleSummary = formatConsoleSummary(config, result, failures);
            System.out.print(consoleSummary);

            if (config.outPath() != null) {
                writeReport(config, result, failures);
                System.out.println("Report written to: " + config.outPath());
            }

            return failures.isEmpty() ? 0 : 1;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            System.err.println("Load test interrupted: " + ex.getMessage());
            return 1;
        } catch (Exception ex) {
            System.err.println("Load test execution failed: " + ex.getMessage());
            return 1;
        }
    }

    private static LoadTestResult executeLoadTest(Config config) throws InterruptedException {
        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(config.timeoutMs()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build()) {
            if (config.warmup() > 0) {
                int warmupThreads = Math.min(config.concurrency(), config.warmup());
                runBatch(client, config, config.warmup(), warmupThreads, false);
            }

            return runBatch(client, config, config.requests(), config.concurrency(), true);
        }
    }

    private static LoadTestResult runBatch(
            HttpClient client,
            Config config,
            int totalRequests,
            int workerCount,
            boolean recordMetrics
    ) throws InterruptedException {
        ConcurrentLinkedQueue<Long> latenciesNanos = new ConcurrentLinkedQueue<>();
        ConcurrentHashMap<Integer, LongAdder> statusCounts = new ConcurrentHashMap<>();
        LongAdder connectionErrors = new LongAdder();
        ConcurrentLinkedQueue<String> sampleErrors = new ConcurrentLinkedQueue<>();

        AtomicInteger nextRequestIndex = new AtomicInteger(0);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(workerCount);
        ExecutorService executor = Executors.newFixedThreadPool(workerCount);

        Instant startedAt = Instant.now();
        long wallStartNanos = System.nanoTime();

        try {
            for (int w = 0; w < workerCount; w++) {
                executor.execute(() -> {
                    try {
                        startGate.await();
                        while (true) {
                            int idx = nextRequestIndex.getAndIncrement();
                            if (idx >= totalRequests) {
                                break;
                            }
                            HttpRequest request = buildRequest(config, idx);
                            long reqStartNanos = System.nanoTime();
                            try {
                                HttpResponse<Void> response =
                                        client.send(request, HttpResponse.BodyHandlers.discarding());
                                long elapsedNanos = System.nanoTime() - reqStartNanos;
                                if (recordMetrics) {
                                    latenciesNanos.add(elapsedNanos);
                                    statusCounts
                                            .computeIfAbsent(response.statusCode(), code -> new LongAdder())
                                            .increment();
                                }
                            } catch (Exception ex) {
                                if (recordMetrics) {
                                    connectionErrors.increment();
                                    if (sampleErrors.size() < 5) {
                                        String detail = ex.getMessage();
                                        if ((detail == null || detail.isBlank()) && ex.getCause() != null) {
                                            detail = ex.getCause().getMessage();
                                        }
                                        sampleErrors.add(detail == null || detail.isBlank()
                                                ? ex.getClass().getSimpleName()
                                                : ex.getClass().getSimpleName() + ": " + detail);
                                    }
                                }
                            }
                        }
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }

            wallStartNanos = System.nanoTime();
            startGate.countDown();
            doneLatch.await();
        } finally {
            executor.shutdownNow();
        }

        long wallElapsedNanos = Math.max(1L, System.nanoTime() - wallStartNanos);
        Instant finishedAt = Instant.now();

        if (!recordMetrics) {
            return null;
        }

        long[] sortedLatencies = new long[latenciesNanos.size()];
        int pos = 0;
        for (Long sample : latenciesNanos) {
            sortedLatencies[pos++] = sample;
        }
        Arrays.sort(sortedLatencies);

        double minMs = sortedLatencies.length == 0 ? 0.0 : nanosToMs(sortedLatencies[0]);
        double p50Ms = nearestRankPercentileMs(sortedLatencies, 50.0);
        double p95Ms = nearestRankPercentileMs(sortedLatencies, 95.0);
        double p99Ms = nearestRankPercentileMs(sortedLatencies, 99.0);
        double maxMs = sortedLatencies.length == 0 ? 0.0 : nanosToMs(sortedLatencies[sortedLatencies.length - 1]);

        Map<Integer, Long> orderedStatuses = new TreeMap<>();
        long count2xx = 0;
        long count401 = 0;
        long count403 = 0;
        long count429 = 0;
        long count5xx = 0;
        long countOtherHttp = 0;

        for (Map.Entry<Integer, LongAdder> entry : statusCounts.entrySet()) {
            int code = entry.getKey();
            long count = entry.getValue().sum();
            orderedStatuses.put(code, count);
            if (code >= 200 && code < 300) {
                count2xx += count;
            } else if (code == 401) {
                count401 += count;
            } else if (code == 403) {
                count403 += count;
            } else if (code == 429) {
                count429 += count;
            } else if (code >= 500 && code < 600) {
                count5xx += count;
            } else {
                countOtherHttp += count;
            }
        }

        double wallElapsedMs = nanosToMs(wallElapsedNanos);
        double throughputRps = wallElapsedMs > 0.0 ? (totalRequests * 1000.0) / wallElapsedMs : 0.0;

        return new LoadTestResult(
                startedAt,
                finishedAt,
                totalRequests,
                sortedLatencies.length,
                wallElapsedMs,
                throughputRps,
                minMs,
                p50Ms,
                p95Ms,
                p99Ms,
                maxMs,
                count2xx,
                count401,
                count403,
                count429,
                count5xx,
                countOtherHttp,
                connectionErrors.sum(),
                orderedStatuses,
                new ArrayList<>(sampleErrors)
        );
    }

    private static HttpRequest buildRequest(Config config, int requestIndex) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(config.uri())
                .timeout(Duration.ofMillis(config.timeoutMs()));

        boolean hasContentType = false;
        boolean hasForwardedFor = false;
        for (HeaderPair header : config.headers()) {
            if ("content-type".equalsIgnoreCase(header.name())) {
                hasContentType = true;
            }
            if ("x-forwarded-for".equalsIgnoreCase(header.name())) {
                hasForwardedFor = true;
            }
            builder.header(header.name(), header.value());
        }

        if (config.body() != null && !hasContentType) {
            builder.header("Content-Type", "application/json");
        }

        if (!hasForwardedFor && config.xForwardedForMode() != XForwardedForMode.NONE) {
            String forwardedIp = config.xForwardedForMode() == XForwardedForMode.SINGLE
                    ? "198.51.100.10"
                    : syntheticRotatingIp(requestIndex);
            builder.header("X-Forwarded-For", forwardedIp);
        }

        HttpRequest.BodyPublisher bodyPublisher = config.body() != null
                ? HttpRequest.BodyPublishers.ofString(config.body(), StandardCharsets.UTF_8)
                : HttpRequest.BodyPublishers.noBody();

        return switch (config.method()) {
            case "GET" -> builder.GET().build();
            case "DELETE" -> config.body() != null
                    ? builder.method("DELETE", bodyPublisher).build()
                    : builder.DELETE().build();
            case "POST" -> builder.POST(bodyPublisher).build();
            case "PUT" -> builder.PUT(bodyPublisher).build();
            case "PATCH" -> builder.method("PATCH", bodyPublisher).build();
            default -> throw new IllegalStateException("Unsupported method: " + config.method());
        };
    }

    private static String syntheticRotatingIp(int idx) {
        int octet2 = 1 + ((idx / 65025) % 250);
        int octet3 = (idx / 254) % 255;
        int octet4 = 1 + (idx % 254);
        return "10." + octet2 + "." + octet3 + "." + octet4;
    }

    /**
     * Computes exact nearest-rank percentile on a sorted nanosecond array, returning milliseconds.
     */
    private static double nearestRankPercentileMs(long[] sortedNanos, double percentile) {
        if (sortedNanos.length == 0) {
            return 0.0;
        }
        int rank = (int) Math.ceil((percentile / 100.0) * sortedNanos.length);
        int index = Math.max(0, Math.min(sortedNanos.length - 1, rank - 1));
        return nanosToMs(sortedNanos[index]);
    }

    private static double nanosToMs(long nanos) {
        return nanos / 1_000_000.0;
    }

    private static List<String> evaluateThresholds(Config config, LoadTestResult result) {
        List<String> failures = new ArrayList<>();
        if (result.connectionErrors() > 0) {
            failures.add(String.format(
                    Locale.ROOT,
                    "Connection errors observed: %d (expected 0)",
                    result.connectionErrors()
            ));
        }
        if (result.count5xx() > config.max5xx()) {
            failures.add(String.format(
                    Locale.ROOT,
                    "5xx responses %d exceeded --max-5xx %d",
                    result.count5xx(),
                    config.max5xx()
            ));
        }
        if (config.maxP95Ms() != null) {
            if (result.completedHttpResponses() == 0) {
                failures.add(String.format(
                        Locale.ROOT,
                        "No completed HTTP responses to evaluate --max-p95-ms %.2f",
                        config.maxP95Ms()
                ));
            } else if (result.p95Ms() > config.maxP95Ms()) {
                failures.add(String.format(
                        Locale.ROOT,
                        "p95 latency %.2f ms exceeded --max-p95-ms %.2f ms",
                        result.p95Ms(),
                        config.maxP95Ms()
                ));
            }
        }
        if (config.min429() != null && result.count429() < config.min429()) {
            failures.add(String.format(
                    Locale.ROOT,
                    "429 responses %d fell below --min-429 %d",
                    result.count429(),
                    config.min429()
            ));
        }
        if (config.max429() != null && result.count429() > config.max429()) {
            failures.add(String.format(
                    Locale.ROOT,
                    "429 responses %d exceeded --max-429 %d",
                    result.count429(),
                    config.max429()
            ));
        }
        return failures;
    }

    private static String formatConsoleSummary(
            Config config,
            LoadTestResult result,
            List<String> failures
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== KPR-PIP Load Test Summary ===\n");
        if (config.scenario() != null) {
            sb.append("Scenario          : ").append(config.scenario()).append('\n');
        }
        sb.append("Target            : ").append(config.method()).append(' ').append(config.uri()).append('\n');
        sb.append("Requests          : ").append(result.totalRequests())
                .append(" (concurrency=").append(config.concurrency())
                .append(", warmup=").append(config.warmup()).append(")\n");
        if (config.xForwardedForMode() != XForwardedForMode.NONE) {
            sb.append("X-Forwarded-For   : ").append(config.xForwardedForMode().cliValue()).append('\n');
        }
        sb.append(String.format(Locale.ROOT, "Elapsed / RPS     : %.2f ms / %.2f req/s%n",
                result.wallElapsedMs(), result.throughputRps()));
        sb.append(String.format(Locale.ROOT,
                "Latency (ms)      : min=%.2f  p50=%.2f  p95=%.2f  p99=%.2f  max=%.2f%n",
                result.minMs(), result.p50Ms(), result.p95Ms(), result.p99Ms(), result.maxMs()));
        sb.append(String.format(Locale.ROOT,
                "Status Breakdown  : 2xx=%d, 401=%d, 403=%d, 429=%d, 5xx=%d, other=%d, connErr=%d%n",
                result.count2xx(), result.count401(), result.count403(),
                result.count429(), result.count5xx(), result.countOtherHttp(),
                result.connectionErrors()));
        if (!result.statusMap().isEmpty()) {
            sb.append("Exact HTTP Codes  : ").append(result.statusMap()).append('\n');
        }
        if (!result.sampleErrors().isEmpty()) {
            sb.append("Sample Errors     : ").append(result.sampleErrors()).append('\n');
        }
        sb.append("Verdict           : ").append(failures.isEmpty() ? "PASS" : "FAIL").append('\n');
        for (String failure : failures) {
            sb.append("  - ").append(failure).append('\n');
        }
        return sb.toString();
    }

    private static void writeReport(Config config, LoadTestResult result, List<String> failures)
            throws IOException {
        Path outPath = config.outPath();
        Path parent = outPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        String fileName = outPath.getFileName().toString().toLowerCase(Locale.ROOT);
        if (fileName.endsWith(".json")) {
            if (config.append()) {
                throw new IllegalArgumentException("--append is only supported for Markdown reports");
            }
            String json = formatJsonReport(config, result, failures);
            Files.writeString(outPath, json, StandardCharsets.UTF_8);
            return;
        }

        boolean appendToExisting = config.append() && Files.exists(outPath) && Files.size(outPath) > 0;
        String markdown = formatMarkdownReport(config, result, failures, !appendToExisting);
        if (appendToExisting) {
            Files.writeString(
                    outPath,
                    markdown,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } else {
            Files.writeString(outPath, markdown, StandardCharsets.UTF_8);
        }
    }

    private static String formatMarkdownReport(
            Config config,
            LoadTestResult result,
            List<String> failures,
            boolean includeHeader
    ) {
        StringBuilder sb = new StringBuilder();
        if (includeHeader) {
            sb.append("# KPR-PIP Load Test Report\n\n");
            sb.append("- **Generated At (UTC):** `").append(ISO_UTC.format(result.finishedAt())).append("`\n");
            sb.append("- **Runner:** `tools/load-test/LoadTestRunner.java` (Java ")
                    .append(System.getProperty("java.version")).append(" `java.net.http.HttpClient`)\n");
            sb.append("- **OS / Arch:** `").append(System.getProperty("os.name"))
                    .append(" / ").append(System.getProperty("os.arch")).append("`\n\n");
        }

        String heading = config.scenario() != null
                ? config.scenario()
                : config.method() + " " + config.uri().getPath();
        sb.append("## Scenario: ").append(heading).append("\n\n");
        sb.append("- **Target:** `").append(config.method()).append(' ').append(config.uri()).append("`\n");
        sb.append("- **Configuration:** `requests=").append(result.totalRequests())
                .append("`, `concurrency=").append(config.concurrency())
                .append("`, `warmup=").append(config.warmup()).append("`");
        if (config.xForwardedForMode() != XForwardedForMode.NONE) {
            sb.append(", `xForwardedForMode=").append(config.xForwardedForMode().cliValue()).append('`');
        }
        sb.append('\n');
        sb.append("- **Window (UTC):** `").append(ISO_UTC.format(result.startedAt()))
                .append("` -> `").append(ISO_UTC.format(result.finishedAt())).append("`\n");
        sb.append("- **Verdict:** **").append(failures.isEmpty() ? "PASS" : "FAIL").append("**\n\n");

        sb.append("| Metric | Value |\n");
        sb.append("| :--- | :--- |\n");
        sb.append(String.format(Locale.ROOT, "| Total Requests | %d |%n", result.totalRequests()));
        sb.append(String.format(Locale.ROOT, "| Elapsed Wall Time | %.2f ms |%n", result.wallElapsedMs()));
        sb.append(String.format(Locale.ROOT, "| Throughput | %.2f req/s |%n", result.throughputRps()));
        sb.append(String.format(Locale.ROOT, "| Latency min / p50 / p95 / p99 / max | %.2f / %.2f / %.2f / %.2f / %.2f ms |%n",
                result.minMs(), result.p50Ms(), result.p95Ms(), result.p99Ms(), result.maxMs()));
        sb.append(String.format(Locale.ROOT, "| HTTP 2xx | %d |%n", result.count2xx()));
        sb.append(String.format(Locale.ROOT, "| HTTP 401 | %d |%n", result.count401()));
        sb.append(String.format(Locale.ROOT, "| HTTP 403 | %d |%n", result.count403()));
        sb.append(String.format(Locale.ROOT, "| HTTP 429 | %d |%n", result.count429()));
        sb.append(String.format(Locale.ROOT, "| HTTP 5xx | %d |%n", result.count5xx()));
        sb.append(String.format(Locale.ROOT, "| HTTP Other | %d |%n", result.countOtherHttp()));
        sb.append(String.format(Locale.ROOT, "| Connection Errors | %d |%n", result.connectionErrors()));
        sb.append("| Exact Status Codes | `").append(result.statusMap()).append("` |\n\n");

        sb.append("**Thresholds:** `max5xx=").append(config.max5xx()).append('`');
        if (config.maxP95Ms() != null) {
            sb.append(String.format(Locale.ROOT, ", `maxP95Ms=%.2f`", config.maxP95Ms()));
        }
        if (config.min429() != null) {
            sb.append(", `min429=").append(config.min429()).append('`');
        }
        if (config.max429() != null) {
            sb.append(", `max429=").append(config.max429()).append('`');
        }
        sb.append("\n\n");

        if (!failures.isEmpty()) {
            sb.append("**Threshold Failures:**\n");
            for (String failure : failures) {
                sb.append("- ").append(failure).append('\n');
            }
            sb.append('\n');
        }

        return sb.toString();
    }

    private static String formatJsonReport(Config config, LoadTestResult result, List<String> failures) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"scenario\": ").append(jsonStringOrNull(config.scenario())).append(",\n");
        sb.append("  \"method\": ").append(jsonString(config.method())).append(",\n");
        sb.append("  \"url\": ").append(jsonString(config.uri().toString())).append(",\n");
        sb.append("  \"requests\": ").append(result.totalRequests()).append(",\n");
        sb.append("  \"concurrency\": ").append(config.concurrency()).append(",\n");
        sb.append("  \"warmup\": ").append(config.warmup()).append(",\n");
        sb.append("  \"xForwardedForMode\": ").append(jsonString(config.xForwardedForMode().cliValue())).append(",\n");
        sb.append("  \"startedAt\": ").append(jsonString(ISO_UTC.format(result.startedAt()))).append(",\n");
        sb.append("  \"finishedAt\": ").append(jsonString(ISO_UTC.format(result.finishedAt()))).append(",\n");
        sb.append(String.format(Locale.ROOT, "  \"elapsedMs\": %.2f,%n", result.wallElapsedMs()));
        sb.append(String.format(Locale.ROOT, "  \"throughputRps\": %.2f,%n", result.throughputRps()));
        sb.append("  \"latencyMs\": {\n");
        sb.append(String.format(Locale.ROOT, "    \"min\": %.2f,%n", result.minMs()));
        sb.append(String.format(Locale.ROOT, "    \"p50\": %.2f,%n", result.p50Ms()));
        sb.append(String.format(Locale.ROOT, "    \"p95\": %.2f,%n", result.p95Ms()));
        sb.append(String.format(Locale.ROOT, "    \"p99\": %.2f,%n", result.p99Ms()));
        sb.append(String.format(Locale.ROOT, "    \"max\": %.2f%n", result.maxMs()));
        sb.append("  },\n");
        sb.append("  \"statusBreakdown\": {\n");
        sb.append("    \"2xx\": ").append(result.count2xx()).append(",\n");
        sb.append("    \"401\": ").append(result.count401()).append(",\n");
        sb.append("    \"403\": ").append(result.count403()).append(",\n");
        sb.append("    \"429\": ").append(result.count429()).append(",\n");
        sb.append("    \"5xx\": ").append(result.count5xx()).append(",\n");
        sb.append("    \"other\": ").append(result.countOtherHttp()).append(",\n");
        sb.append("    \"connectionErrors\": ").append(result.connectionErrors()).append(",\n");
        sb.append("    \"exactCodes\": {");
        int i = 0;
        for (Map.Entry<Integer, Long> entry : result.statusMap().entrySet()) {
            if (i++ > 0) {
                sb.append(", ");
            }
            sb.append('"').append(entry.getKey()).append("\": ").append(entry.getValue());
        }
        sb.append("}\n");
        sb.append("  },\n");
        sb.append("  \"passed\": ").append(failures.isEmpty()).append(",\n");
        sb.append("  \"failures\": [");
        for (int f = 0; f < failures.size(); f++) {
            if (f > 0) {
                sb.append(", ");
            }
            sb.append(jsonString(failures.get(f)));
        }
        sb.append("]\n");
        sb.append("}\n");
        return sb.toString();
    }

    private static String jsonStringOrNull(String value) {
        return value == null ? "null" : jsonString(value);
    }

    private static String jsonString(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 4);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static Optional<Config> parseArgs(String[] args) {
        String urlStr = null;
        String method = "GET";
        int requests = 200;
        int concurrency = 20;
        int warmup = 10;
        List<HeaderPair> headers = new ArrayList<>();
        String body = null;
        XForwardedForMode xForwardedForMode = XForwardedForMode.NONE;
        Double maxP95Ms = null;
        long max5xx = 0L;
        Long min429 = null;
        Long max429 = null;
        Path outPath = null;
        String scenario = null;
        boolean append = false;
        long timeoutMs = 10_000L;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--help", "-h" -> {
                    return Optional.empty();
                }
                case "--url" -> urlStr = requireValue(args, ++i, "--url");
                case "--method" -> method = requireValue(args, ++i, "--method").toUpperCase(Locale.ROOT);
                case "--requests" -> requests = parsePositiveInt(requireValue(args, ++i, "--requests"), "--requests");
                case "--concurrency" -> concurrency = parsePositiveInt(requireValue(args, ++i, "--concurrency"), "--concurrency");
                case "--warmup" -> warmup = parseNonNegativeInt(requireValue(args, ++i, "--warmup"), "--warmup");
                case "--header" -> headers.add(parseHeader(requireValue(args, ++i, "--header")));
                case "--body" -> body = requireValue(args, ++i, "--body");
                case "--x-forwarded-for-mode" -> xForwardedForMode = XForwardedForMode.fromCli(
                        requireValue(args, ++i, "--x-forwarded-for-mode"));
                case "--max-p95-ms" -> maxP95Ms = parsePositiveDouble(requireValue(args, ++i, "--max-p95-ms"), "--max-p95-ms");
                case "--max-5xx" -> max5xx = parseNonNegativeLong(requireValue(args, ++i, "--max-5xx"), "--max-5xx");
                case "--min-429" -> min429 = parseNonNegativeLong(requireValue(args, ++i, "--min-429"), "--min-429");
                case "--max-429" -> max429 = parseNonNegativeLong(requireValue(args, ++i, "--max-429"), "--max-429");
                case "--out" -> outPath = Path.of(requireValue(args, ++i, "--out"));
                case "--scenario" -> scenario = requireValue(args, ++i, "--scenario");
                case "--append" -> append = true;
                case "--timeout-ms" -> timeoutMs = parsePositiveLong(requireValue(args, ++i, "--timeout-ms"), "--timeout-ms");
                default -> throw new IllegalArgumentException("Unknown option: " + arg);
            }
        }

        if (urlStr == null || urlStr.isBlank()) {
            throw new IllegalArgumentException("--url is required");
        }
        URI uri;
        try {
            uri = URI.create(urlStr.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid --url: " + urlStr);
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("--url must use http or https scheme: " + urlStr);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("--url must include a valid host: " + urlStr);
        }
        if (!ALLOWED_METHODS.contains(method)) {
            throw new IllegalArgumentException("Unsupported --method '" + method + "' (allowed: " + ALLOWED_METHODS + ")");
        }
        if (min429 != null && max429 != null && min429 > max429) {
            throw new IllegalArgumentException("--min-429 (" + min429 + ") cannot exceed --max-429 (" + max429 + ")");
        }

        return Optional.of(new Config(
                uri,
                method,
                requests,
                concurrency,
                warmup,
                List.copyOf(headers),
                body,
                xForwardedForMode,
                maxP95Ms,
                max5xx,
                min429,
                max429,
                outPath,
                scenario,
                append,
                timeoutMs
        ));
    }

    private static String requireValue(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    private static HeaderPair parseHeader(String raw) {
        int colon = raw.indexOf(':');
        if (colon <= 0) {
            throw new IllegalArgumentException("Invalid --header '" + raw + "'. Expected \"Key: Value\".");
        }
        String name = raw.substring(0, colon).trim();
        String value = raw.substring(colon + 1).trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Header name cannot be empty in '" + raw + "'");
        }
        return new HeaderPair(name, value);
    }

    private static int parsePositiveInt(String raw, String flag) {
        try {
            int val = Integer.parseInt(raw);
            if (val <= 0) {
                throw new IllegalArgumentException(flag + " must be > 0");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid integer for " + flag + ": " + raw);
        }
    }

    private static int parseNonNegativeInt(String raw, String flag) {
        try {
            int val = Integer.parseInt(raw);
            if (val < 0) {
                throw new IllegalArgumentException(flag + " must be >= 0");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid integer for " + flag + ": " + raw);
        }
    }

    private static long parsePositiveLong(String raw, String flag) {
        try {
            long val = Long.parseLong(raw);
            if (val <= 0) {
                throw new IllegalArgumentException(flag + " must be > 0");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid long for " + flag + ": " + raw);
        }
    }

    private static long parseNonNegativeLong(String raw, String flag) {
        try {
            long val = Long.parseLong(raw);
            if (val < 0) {
                throw new IllegalArgumentException(flag + " must be >= 0");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid long for " + flag + ": " + raw);
        }
    }

    private static double parsePositiveDouble(String raw, String flag) {
        try {
            double val = Double.parseDouble(raw);
            if (Double.isNaN(val) || Double.isInfinite(val) || val <= 0.0) {
                throw new IllegalArgumentException(flag + " must be > 0");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid number for " + flag + ": " + raw);
        }
    }

    private static void printUsage() {
        System.out.println("""
                KPR-PIP Standalone LoadTestRunner (Java 21 HttpClient)

                Usage:
                  java tools/load-test/LoadTestRunner.java --url <url> [options]

                Required:
                  --url <full-http-url>                Target HTTP/HTTPS endpoint URL

                Request Options:
                  --method <GET|POST|PUT|PATCH|DELETE> HTTP method (default: GET)
                  --requests <int>                     Measured request count (default: 200)
                  --concurrency <int>                  Worker thread count (default: 20)
                  --warmup <int>                       Warmup requests excluded from stats (default: 10)
                  --header "Key: Value"                Repeatable HTTP header
                  --body <json-string>                 Request body payload (defaults Content-Type: application/json)
                  --x-forwarded-for-mode <single|rotating>
                                                       Emit single or per-request rotating X-Forwarded-For IP
                  --timeout-ms <long>                  Connect & request timeout in ms (default: 10000)

                Threshold Assertions (non-zero exit if breached):
                  --max-p95-ms <double>                Maximum allowed p95 latency in ms
                  --max-5xx <long>                     Maximum allowed HTTP 5xx responses (default: 0)
                  --min-429 <long>                     Minimum required HTTP 429 responses
                  --max-429 <long>                     Maximum allowed HTTP 429 responses

                Reporting Options:
                  --scenario <label>                   Optional scenario name for output & report headings
                  --out <path>                         Write Markdown (.md) or JSON (.json) report
                  --append                             Append scenario section to existing Markdown --out file
                  --help, -h                           Show this help message
                """);
    }

    private enum XForwardedForMode {
        NONE("none"),
        SINGLE("single"),
        ROTATING("rotating");

        private final String cliValue;

        XForwardedForMode(String cliValue) {
            this.cliValue = cliValue;
        }

        String cliValue() {
            return cliValue;
        }

        static XForwardedForMode fromCli(String raw) {
            return switch (raw.toLowerCase(Locale.ROOT)) {
                case "single" -> SINGLE;
                case "rotating" -> ROTATING;
                default -> throw new IllegalArgumentException(
                        "Invalid --x-forwarded-for-mode '" + raw + "' (expected: single or rotating)");
            };
        }
    }

    private record HeaderPair(String name, String value) {
    }

    private record Config(
            URI uri,
            String method,
            int requests,
            int concurrency,
            int warmup,
            List<HeaderPair> headers,
            String body,
            XForwardedForMode xForwardedForMode,
            Double maxP95Ms,
            long max5xx,
            Long min429,
            Long max429,
            Path outPath,
            String scenario,
            boolean append,
            long timeoutMs
    ) {
    }

    private record LoadTestResult(
            Instant startedAt,
            Instant finishedAt,
            int totalRequests,
            int completedHttpResponses,
            double wallElapsedMs,
            double throughputRps,
            double minMs,
            double p50Ms,
            double p95Ms,
            double p99Ms,
            double maxMs,
            long count2xx,
            long count401,
            long count403,
            long count429,
            long count5xx,
            long countOtherHttp,
            long connectionErrors,
            Map<Integer, Long> statusMap,
            List<String> sampleErrors
    ) {
    }
}
