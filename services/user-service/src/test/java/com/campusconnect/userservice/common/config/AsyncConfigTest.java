package com.campusconnect.userservice.common.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The mail pool's two reasons to refuse an email must log different messages, otherwise the log
 * sends you looking for the wrong cause. Plain unit test: no Spring context, no Docker.
 */
@ExtendWith(OutputCaptureExtension.class)
class AsyncConfigTest {

    private final ThreadPoolTaskExecutor mailPool = new AsyncConfig().mailExecutor();
    private final CountDownLatch releaseEmails = new CountDownLatch(1);

    @BeforeEach
    void startPool() {
        mailPool.initialize(); // outside Spring, nobody else starts it
    }

    @AfterEach
    void stopPool() {
        releaseEmails.countDown();
        mailPool.shutdown();
    }

    @Test
    void fullQueueIsLoggedAsFull(CapturedOutput log) {
        Runnable slowEmail = () -> waitForRelease();
        for (int i = 0; i < 4 + 100; i++) {
            mailPool.execute(slowEmail); // fills all 4 threads and the 100 queue places
        }

        mailPool.execute(slowEmail); // the 105th has nowhere to go

        assertThat(log).contains("Mail queue is full");
    }

    @Test
    void emailDuringShutdownIsLoggedAsShutdown(CapturedOutput log) {
        mailPool.shutdown();

        mailPool.execute(() -> { });

        assertThat(log).contains("Mail pool is shutting down").doesNotContain("Mail queue is full");
    }

    private void waitForRelease() {
        try {
            releaseEmails.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
