package com.dayora.demo;

/**
 * Adds one area of demo data (finance, lectures, deadlines, shifts...). Each epic contributes its own bean, so
 * the seed generator grows with the product without editing shared code (E00-11).
 */
public interface SeedContributor {

    /** Lower runs first. Finance 10, academic 20, assessments 30, study 40, work 50, personal 60. */
    int order();

    /** Short name printed in the seed log. */
    String name();

    void seed(SeedContext ctx);
}
