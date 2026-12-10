package com.studentrecords.model;

/**
 * One horizontal bar of a dashboard chart. The width is pre-computed in the service
 * layer so templates stay free of arithmetic.
 *
 * @param percent width of the bar, 0-100
 * @param tone    CSS modifier: primary, success, warning, danger, muted
 */
public record ChartBar(String label, long value, int percent, String tone) {

    public static ChartBar of(String label, long value, long max, String tone) {
        int percent = max <= 0 ? 0 : (int) Math.round(value * 100.0 / max);
        if (value > 0 && percent == 0) {
            percent = 1; // keep tiny values visible
        }
        return new ChartBar(label, value, percent, tone);
    }
}
