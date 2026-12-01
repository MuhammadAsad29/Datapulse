package com.datapulse.model;

import java.util.List;

/** Outcome of one processing run (sequential, parallel or distributed). */
public record ProcessingReport(String label, List<StatsResult> results, double elapsedMs,
                               int workers, long valuesProcessed) { }
