package com.studentrecords.service;

import com.studentrecords.model.AttendanceStats;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.assertj.core.api.Assertions.assertThat;

class AttendanceStatsTest {
    @ParameterizedTest
    @CsvSource({
        "3,1,0,0,75.0%,false",
        "2,2,0,0,50.0%,true",
        "3,0,1,2,100.0%,false",
        "0,0,0,0,No attendance recorded yet.,false",
        "0,0,0,3,No counted attendance days yet.,false",
        "0,3,0,0,0.0%,true",
        "7499,2501,0,0,75.0%,true"
    })
    void countsOnlyClassDaysAndUsesUnroundedRate(int present,int absent,int late,int excused,String label,boolean low) {
        var stats = new AttendanceStats(present,absent,late,excused,0,75);
        assertThat(stats.display()).isEqualTo(label);
        assertThat(stats.below()).isEqualTo(low);
    }
}
