package com.campusconnect.userservice.common.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Background threads for sending email, so an HTTP request never waits for SMTP (F01 decision D10).
 *
 * <p>The pool is deliberately small and bounded (the "bulkhead" pattern): if the mail server hangs,
 * at most 4 threads and 100 queued emails are stuck, and the rest of the service keeps working.
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String MAIL_EXECUTOR = "mailExecutor";

    @Bean(MAIL_EXECUTOR)
    ThreadPoolTaskExecutor mailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("mail-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        // Queue full: drop the email rather than block request threads. The user can press "resend".
        executor.setRejectedExecutionHandler((task, pool) ->
                log.warn("Mail queue is full; an email was not sent"));
        // On shutdown (e.g. a redeploy), finish sending what is already queued.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }
}
