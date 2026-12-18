package com.femsq.web.audit.reconcile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Unit-тесты {@link Type5RaMatchFallback} (0098 forever-NEW / identity fallback).
 */
class Type5RaMatchFallbackTest {

    @Test
    void canonicalHitPreferredOverUnique() {
        assertEquals(
                Type5RaMatchFallback.Kind.MATCHED_CANONICAL,
                Type5RaMatchFallback.classify(1, 1));
    }

    @Test
    void uniqueFallbackWhenCanonicalMiss() {
        assertEquals(
                Type5RaMatchFallback.Kind.MATCHED_UNIQUE_KEY,
                Type5RaMatchFallback.classify(0, 1));
    }

    @Test
    void trueNewWhenBothMiss() {
        assertEquals(Type5RaMatchFallback.Kind.NEW, Type5RaMatchFallback.classify(0, 0));
    }

    @Test
    void ambiguousCanonical() {
        assertEquals(
                Type5RaMatchFallback.Kind.AMBIGUOUS_CANONICAL,
                Type5RaMatchFallback.classify(2, 0));
    }

    @Test
    void ambiguousUniqueFallback() {
        assertEquals(
                Type5RaMatchFallback.Kind.AMBIGUOUS_UNIQUE_KEY,
                Type5RaMatchFallback.classify(0, 2));
    }
}
