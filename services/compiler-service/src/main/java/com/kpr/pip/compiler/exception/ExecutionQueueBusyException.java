package com.kpr.pip.compiler.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception raised when the bounded sandbox execution semaphore cannot be acquired in time (HTTP 429).
 */
public class ExecutionQueueBusyException extends CompilerException {

    private final int retryAfterSeconds;

    public ExecutionQueueBusyException(int retryAfterSeconds) {
        super(
            HttpStatus.TOO_MANY_REQUESTS,
            "EXECUTION_QUEUE_BUSY",
            "execution-queue-busy",
            "The code execution sandbox is currently at capacity. Please retry shortly."
        );
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public int getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
