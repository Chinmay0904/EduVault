package com.studentrecords.dto;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public class AttendanceBatch {
    public static class Mark {
        @Positive private long studentId;
        @Min(0) private int version;
        private String choice;
        @Size(max=200) private String remarks;

        public Mark() {}
        public Mark(long studentId, int version, String choice, String remarks) {
            this.studentId = studentId;
            this.version = version;
            this.choice = choice;
            this.remarks = remarks;
        }
        public long getStudentId() { return studentId; }
        public int getVersion() { return version; }
        public String getChoice() { return choice; }
        public String getRemarks() { return remarks; }
        public void setStudentId(long value) { studentId = value; }
        public void setVersion(int value) { version = value; }
        public void setChoice(String value) { choice = value; }
        public void setRemarks(String value) { remarks = value; }
    }
    @Valid @NotEmpty @Size(max=50)
    private List<@NotNull Mark> marks;

    public List<Mark> getMarks() { return marks; }
    public void setMarks(List<Mark> marks) { this.marks = marks; }
}
