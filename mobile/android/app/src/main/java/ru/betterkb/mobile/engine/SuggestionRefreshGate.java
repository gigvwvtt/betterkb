package ru.betterkb.mobile.engine;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Generation tokens for delayed candidate refresh tasks. Advancing the gate
 * invalidates every task scheduled before a synchronous mutation such as
 * blocking or unblocking a word.
 */
final class SuggestionRefreshGate {
    private final AtomicInteger sequence = new AtomicInteger();

    int current() {
        return sequence.get();
    }

    int advance() {
        return sequence.incrementAndGet();
    }

    boolean isCurrent(int token) {
        return token == sequence.get();
    }

    boolean isStale(int token) {
        return token != sequence.get();
    }
}
