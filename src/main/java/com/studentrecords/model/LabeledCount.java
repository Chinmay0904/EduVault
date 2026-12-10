package com.studentrecords.model;

/** Simple label/value pair returned by GROUP BY queries. */
public record LabeledCount(String label, long value) {
}
