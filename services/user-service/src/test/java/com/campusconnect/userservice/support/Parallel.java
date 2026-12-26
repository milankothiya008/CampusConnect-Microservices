package com.campusconnect.userservice.support;

import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.error.BusinessException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** For race-condition tests: many threads make the same call at the same moment. */
public final class Parallel {

    private Parallel() {
    }

    /**
     * Starts {@code threads} threads that wait at a gate, opens the gate, and returns what each call gave:
     * its return value, or the {@code ErrorCode} of the {@link BusinessException} it threw.
     * Any other exception fails the test.
     */
    public static List<Object> callAtTheSameMoment(int threads, Callable<?> call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch gate = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    gate.await();
                    try {
                        return call.call();
                    } catch (BusinessException refused) {
                        return refused.errorCode();
                    }
                }));
            }
            gate.countDown();
            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get());
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }

    /** How many calls returned normally. */
    public static long successes(List<Object> outcomes) {
        long count = 0;
        for (Object outcome : outcomes) {
            if (!(outcome instanceof ErrorCode)) {
                count++;
            }
        }
        return count;
    }

    /** The error codes of the calls that failed. */
    public static List<ErrorCode> failures(List<Object> outcomes) {
        List<ErrorCode> errors = new ArrayList<>();
        for (Object outcome : outcomes) {
            if (outcome instanceof ErrorCode errorCode) {
                errors.add(errorCode);
            }
        }
        return errors;
    }
}
