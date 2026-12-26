package com.studentrecords.model;

import java.util.Locale;

public record AttendanceStats(long present, long absent, long late, long excused, long days, int threshold) {
    public long counted() { return present + late + absent; }
    public long entries() { return counted() + excused; }
    public double rate() { return counted() == 0 ? 0 : (present + late) * 100.0 / counted(); }
    public boolean below() { return counted() > 0 && (present + late) * 100 < threshold * counted(); }

    public String display() {
        if (entries() == 0) return "No attendance recorded yet.";
        if (counted() == 0) return "No counted attendance days yet.";
        return String.format(Locale.ROOT, "%.1f%%", rate());
    }
}
