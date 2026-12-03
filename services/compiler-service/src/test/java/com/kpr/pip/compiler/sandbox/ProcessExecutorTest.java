package com.kpr.pip.compiler.sandbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.kpr.pip.compiler.entity.ProgrammingLanguage;
import com.kpr.pip.compiler.entity.SubmissionVerdict;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProcessExecutorTest {

    @TempDir
    Path tempRoot;

    private SandboxWorkspace workspace;

    @AfterEach
    void cleanup() {
        if (workspace != null) {
            workspace.cleanupOrphanedWorkspaces();
        }
    }

    private SandboxExecutionService createService(int maxConcurrency, long compileTimeoutMs, int maxOutputBytes) {
        SandboxProperties props = new SandboxProperties(
            tempRoot.toString(),
            maxConcurrency,
            2000L,
            2500,
            5000,
            compileTimeoutMs,
            25000L,
            20,
            65536,
            maxOutputBytes,
            5,
            256,
            32,
            16
        );
        workspace = new SandboxWorkspace(props);
        return new SandboxExecutionService(
            props,
            workspace,
            new ProcessExecutor(),
            List.of(new JavaRunner(), new CppRunner(), new PythonRunner(), new JavaScriptRunner())
        );
    }

    @Test
    void compilesAndRunsJavaAcrossMultipleTestCasesAndSanitizesEnv() {
        SandboxExecutionService service = createService(1, 10000L, 65536);
        String source = """
            import java.util.Scanner;
            public class Main {
                public static void main(String[] args) {
                    Scanner sc = new Scanner(System.in);
                    int a = sc.nextInt();
                    int b = sc.nextInt();
                    String leakedJwt = System.getenv("JWT_PUBLIC_KEY");
                    System.out.println((a + b) + (leakedJwt == null ? "" : "_LEAK"));
                }
            }
            """;

        SandboxExecutionService.BatchExecutionOutcome outcome = service.executeBatch(
            ProgrammingLanguage.JAVA,
            source,
            List.of(
                new SandboxExecutionService.SandboxTestCaseSpec("2 3\n", "5"),
                new SandboxExecutionService.SandboxTestCaseSpec("10 20\n", "30\n")
            ),
            3000,
            true
        );

        assertThat(outcome.compiled()).isTrue();
        assertThat(outcome.overallVerdict()).isEqualTo(SubmissionVerdict.ACCEPTED);
        assertThat(outcome.caseResults()).hasSize(2);
        assertThat(outcome.caseResults()).allMatch(SandboxExecutionService.CaseExecutionOutcome::passed);
        assertThat(Files.exists(tempRoot)).isTrue();
    }

    @Test
    void enforcesTimeoutAndMarksTimeLimitExceeded() {
        SandboxExecutionService service = createService(1, 10000L, 65536);
        String infiniteSleepJava = """
            public class Main {
                public static void main(String[] args) throws Exception {
                    Thread.sleep(10000);
                }
            }
            """;

        SandboxExecutionService.SingleRunOutcome outcome = service.executeSingle(
            ProgrammingLanguage.JAVA,
            infiniteSleepJava,
            "",
            500
        );

        assertThat(outcome.compiled()).isTrue();
        assertThat(outcome.timedOut()).isTrue();
        assertThat(outcome.verdict()).isEqualTo(SubmissionVerdict.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void capsOutputBytesWithoutHanging() {
        SandboxExecutionService service = createService(1, 10000L, 2048);
        String noisyJava = """
            public class Main {
                public static void main(String[] args) {
                    String chunk = "A".repeat(1024);
                    for (int i = 0; i < 64; i++) {
                        System.out.println(chunk);
                    }
                }
            }
            """;

        SandboxExecutionService.SingleRunOutcome outcome = service.executeSingle(
            ProgrammingLanguage.JAVA,
            noisyJava,
            "",
            3000
        );

        assertThat(outcome.compiled()).isTrue();
        assertThat(outcome.verdict()).isEqualTo(SubmissionVerdict.ACCEPTED);
        assertThat(outcome.stdout()).contains("output truncated at 2048 bytes");
        assertThat(outcome.stdout().length()).isLessThan(4096);
    }

    @Test
    void normalizesLineEndingsAndAggregatesVerdictsDeterministically() {
        assertThat(SandboxExecutionService.normalizeOutput("42  \r\n99 \r\n\r\n")).isEqualTo("42\n99");

        SubmissionVerdict aggregated = SandboxExecutionService.aggregateVerdict(List.of(
            new SandboxExecutionService.CaseExecutionOutcome(true, "1", "", 10, SubmissionVerdict.ACCEPTED),
            new SandboxExecutionService.CaseExecutionOutcome(false, "2", "", 10, SubmissionVerdict.WRONG_ANSWER),
            new SandboxExecutionService.CaseExecutionOutcome(false, "", "err", 10, SubmissionVerdict.RUNTIME_ERROR),
            new SandboxExecutionService.CaseExecutionOutcome(false, "", "tle", 500, SubmissionVerdict.TIME_LIMIT_EXCEEDED)
        ));
        assertThat(aggregated).isEqualTo(SubmissionVerdict.TIME_LIMIT_EXCEEDED);
    }
}
