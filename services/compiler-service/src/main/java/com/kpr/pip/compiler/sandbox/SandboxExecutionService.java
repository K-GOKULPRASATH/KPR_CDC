package com.kpr.pip.compiler.sandbox;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import com.kpr.pip.compiler.exception.BusinessRuleException;
import com.kpr.pip.compiler.exception.ExecutionQueueBusyException;
import com.kpr.pip.compiler.exception.SandboxUnavailableException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/**
 * Coordinates bounded-concurrency compile + batch execution sessions inside ephemeral workspaces.
 */
@Service
public class SandboxExecutionService {

    private final SandboxProperties properties;
    private final SandboxWorkspace workspace;
    private final ProcessExecutor processExecutor;
    private final Map<ProgrammingLanguage, LanguageRunner> runners;
    private final Semaphore concurrencySemaphore;

    public SandboxExecutionService(
        SandboxProperties properties,
        SandboxWorkspace workspace,
        ProcessExecutor processExecutor,
        List<LanguageRunner> runnerList
    ) {
        this.properties = properties;
        this.workspace = workspace;
        this.processExecutor = processExecutor;
        this.runners = new EnumMap<>(ProgrammingLanguage.class);
        for (LanguageRunner runner : runnerList) {
            this.runners.put(runner.language(), runner);
        }
        this.concurrencySemaphore = new Semaphore(properties.maxConcurrentExecutions(), true);
    }

    /**
     * Executes a single stateless code run (custom stdin) without DB grading.
     */
    public SingleRunOutcome executeSingle(
        ProgrammingLanguage language,
        String sourceCode,
        String stdinInput,
        Integer requestedTimeoutMs
    ) {
        BatchExecutionOutcome batch = executeBatch(
            language,
            sourceCode,
            List.of(new SandboxTestCaseSpec(stdinInput != null ? stdinInput : "", null)),
            requestedTimeoutMs,
            false
        );

        if (!batch.compiled()) {
            return new SingleRunOutcome(
                SubmissionVerdict.COMPILATION_ERROR,
                "",
                batch.compilerStderr(),
                batch.totalDurationMs(),
                false,
                false
            );
        }

        CaseExecutionOutcome single = batch.caseResults().getFirst();
        return new SingleRunOutcome(
            single.verdict(),
            single.stdout(),
            single.stderr(),
            single.executionTimeMs(),
            single.verdict() == SubmissionVerdict.TIME_LIMIT_EXCEEDED,
            true
        );
    }

    /**
     * Compiles once and executes an ordered list of test cases under strict concurrency and budget caps.
     */
    public BatchExecutionOutcome executeBatch(
        ProgrammingLanguage language,
        String sourceCode,
        List<SandboxTestCaseSpec> testCases,
        Integer requestedTimeoutMs,
        boolean evaluateExpectedOutput
    ) {
        validateLimits(sourceCode, testCases);
        LanguageRunner runner = runners.get(language);
        if (runner == null) {
            throw new SandboxUnavailableException("No runner configured for language " + language);
        }

        long perCaseTimeoutMs = resolveTimeoutMs(requestedTimeoutMs);
        boolean acquired = acquireSlot();
        if (!acquired) {
            int retrySeconds = (int) Math.max(1L, Math.ceil(properties.queueAcquireTimeoutMs() / 1000.0));
            throw new ExecutionQueueBusyException(retrySeconds);
        }

        Path sessionDir = null;
        long batchStartNanos = System.nanoTime();
        try {
            sessionDir = workspace.createSessionDir();
            runner.writeSourceFile(sessionDir, sourceCode);

            ProcessExecutionResult compileResult = runner.compile(sessionDir, processExecutor, properties);
            if (compileResult != null && (compileResult.timedOut() || compileResult.exitCode() != 0)) {
                String compileStderr = compileResult.timedOut()
                    ? "Compilation timed out after " + properties.compileTimeoutMs() + " ms.\n" + compileResult.stderr()
                    : compileResult.stderr();
                List<CaseExecutionOutcome> skippedCases = new ArrayList<>(testCases.size());
                for (int i = 0; i < testCases.size(); i++) {
                    skippedCases.add(new CaseExecutionOutcome(
                        false,
                        "",
                        "",
                        0L,
                        SubmissionVerdict.COMPILATION_ERROR
                    ));
                }
                long elapsed = elapsedMs(batchStartNanos);
                return new BatchExecutionOutcome(
                    SubmissionVerdict.COMPILATION_ERROR,
                    false,
                    compileStderr,
                    elapsed,
                    skippedCases
                );
            }

            List<CaseExecutionOutcome> outcomes = new ArrayList<>(testCases.size());
            long totalRuntimeMs = 0L;

            for (SandboxTestCaseSpec testCase : testCases) {
                long remainingBudgetMs = properties.totalBudgetMs() - elapsedMs(batchStartNanos);
                if (remainingBudgetMs <= 0) {
                    outcomes.add(new CaseExecutionOutcome(
                        false,
                        "",
                        "Submission total execution budget (" + properties.totalBudgetMs() + " ms) exceeded.",
                        0L,
                        SubmissionVerdict.TIME_LIMIT_EXCEEDED
                    ));
                    continue;
                }

                long effectiveTimeout = Math.min(perCaseTimeoutMs, Math.max(250L, remainingBudgetMs));
                ProcessExecutionResult runResult = runner.runCase(
                    sessionDir,
                    testCase.stdinInput() != null ? testCase.stdinInput() : "",
                    effectiveTimeout,
                    processExecutor,
                    properties
                );
                totalRuntimeMs += runResult.durationMs();

                CaseExecutionOutcome caseOutcome = evaluateCaseResult(
                    runResult,
                    testCase.expectedOutput(),
                    evaluateExpectedOutput
                );
                outcomes.add(caseOutcome);
            }

            SubmissionVerdict overall = aggregateVerdict(outcomes);
            return new BatchExecutionOutcome(overall, true, "", totalRuntimeMs, outcomes);
        } catch (IOException ex) {
            throw new SandboxUnavailableException("Failed to prepare isolated sandbox workspace", ex);
        } finally {
            workspace.deleteRecursivelyQuietly(sessionDir);
            concurrencySemaphore.release();
        }
    }

    private CaseExecutionOutcome evaluateCaseResult(
        ProcessExecutionResult runResult,
        String expectedOutput,
        boolean evaluateExpectedOutput
    ) {
        if (runResult.timedOut()) {
            return new CaseExecutionOutcome(
                false,
                runResult.stdout(),
                runResult.stderr(),
                runResult.durationMs(),
                SubmissionVerdict.TIME_LIMIT_EXCEEDED
            );
        }
        if (runResult.exitCode() != 0) {
            return new CaseExecutionOutcome(
                false,
                runResult.stdout(),
                runResult.stderr(),
                runResult.durationMs(),
                SubmissionVerdict.RUNTIME_ERROR
            );
        }
        if (!evaluateExpectedOutput) {
            return new CaseExecutionOutcome(
                true,
                runResult.stdout(),
                runResult.stderr(),
                runResult.durationMs(),
                SubmissionVerdict.ACCEPTED
            );
        }

        boolean matched = normalizeOutput(runResult.stdout()).equals(normalizeOutput(expectedOutput));
        return new CaseExecutionOutcome(
            matched,
            runResult.stdout(),
            runResult.stderr(),
            runResult.durationMs(),
            matched ? SubmissionVerdict.ACCEPTED : SubmissionVerdict.WRONG_ANSWER
        );
    }

    /**
     * Aggregates per-case verdicts using precedence:
     * COMPILATION_ERROR > TIME_LIMIT_EXCEEDED > RUNTIME_ERROR > WRONG_ANSWER > ACCEPTED.
     */
    public static SubmissionVerdict aggregateVerdict(List<CaseExecutionOutcome> outcomes) {
        boolean hasTle = false;
        boolean hasRuntime = false;
        boolean hasWrong = false;
        for (CaseExecutionOutcome outcome : outcomes) {
            switch (outcome.verdict()) {
                case COMPILATION_ERROR -> {
                    return SubmissionVerdict.COMPILATION_ERROR;
                }
                case TIME_LIMIT_EXCEEDED -> hasTle = true;
                case RUNTIME_ERROR -> hasRuntime = true;
                case WRONG_ANSWER -> hasWrong = true;
                case ACCEPTED -> {
                }
            }
        }
        if (hasTle) {
            return SubmissionVerdict.TIME_LIMIT_EXCEEDED;
        }
        if (hasRuntime) {
            return SubmissionVerdict.RUNTIME_ERROR;
        }
        if (hasWrong) {
            return SubmissionVerdict.WRONG_ANSWER;
        }
        return SubmissionVerdict.ACCEPTED;
    }

    /**
     * Normalizes line endings (`\r\n` -> `\n`), trims trailing spaces on each line, and strips trailing blank lines.
     */
    public static String normalizeOutput(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String unified = raw.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = unified.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(lines[i].stripTrailing());
        }
        return sb.toString().stripTrailing();
    }

    private void validateLimits(String sourceCode, List<SandboxTestCaseSpec> testCases) {
        if (sourceCode == null || sourceCode.isBlank()) {
            throw new BusinessRuleException("EMPTY_SOURCE_CODE", "Source code cannot be blank.");
        }
        if (sourceCode.length() > properties.maxSourceLength()) {
            throw new BusinessRuleException(
                "SOURCE_CODE_TOO_LARGE",
                "Source code exceeds maximum length of " + properties.maxSourceLength() + " characters."
            );
        }
        if (testCases == null || testCases.isEmpty()) {
            throw new BusinessRuleException("TEST_CASES_REQUIRED", "At least one test case is required.");
        }
        if (testCases.size() > properties.maxTestCases()) {
            throw new BusinessRuleException(
                "TOO_MANY_TEST_CASES",
                "At most " + properties.maxTestCases() + " test cases can be executed per request."
            );
        }
    }

    private long resolveTimeoutMs(Integer requestedTimeoutMs) {
        if (requestedTimeoutMs == null) {
            return properties.defaultTimeoutMs();
        }
        return Math.max(500L, Math.min(requestedTimeoutMs, properties.maxTimeoutMs()));
    }

    private boolean acquireSlot() {
        try {
            return concurrencySemaphore.tryAcquire(properties.queueAcquireTimeoutMs(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private long elapsedMs(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }

    public record SandboxTestCaseSpec(String stdinInput, String expectedOutput) {
    }

    public record CaseExecutionOutcome(
        boolean passed,
        String stdout,
        String stderr,
        long executionTimeMs,
        SubmissionVerdict verdict
    ) {
    }

    public record BatchExecutionOutcome(
        SubmissionVerdict overallVerdict,
        boolean compiled,
        String compilerStderr,
        long totalDurationMs,
        List<CaseExecutionOutcome> caseResults
    ) {
    }

    public record SingleRunOutcome(
        SubmissionVerdict verdict,
        String stdout,
        String stderr,
        long executionTimeMs,
        boolean timedOut,
        boolean compiled
    ) {
    }
}
