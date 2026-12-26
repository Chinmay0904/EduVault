package com.studentrecords.service;

import com.studentrecords.dao.*;
import com.studentrecords.dao.AttendanceDao.Row;
import com.studentrecords.dto.AttendanceBatch.Mark;
import com.studentrecords.dto.AttendanceFilter;
import com.studentrecords.model.AttendanceStats;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.util.CsvWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.*;
import java.time.*;
import java.util.*;

@Service
public class AttendanceService {
    public static final List<String> STATUSES = List.of("PRESENT","ABSENT","LATE","EXCUSED");
    private final AttendanceDao dao;
    private final UserDao users;
    private final ZoneId zone;
    private final int limit;

    public AttendanceService(AttendanceDao dao, UserDao users, @Value("${app.attendance.zone}") String zone,
                             @Value("${app.export.max-rows}") int limit) {
        this.dao = dao;
        this.users = users;
        this.zone = ZoneId.of(zone);
        this.limit = limit;
    }

    public LocalDate today() { return LocalDate.now(zone); }
    public int limit() { return limit; }
    public AttendanceStats daily() { return dao.stats(null,null,today()); }
    public AttendanceStats overall(long student) { return dao.stats(student,null,null); }
    public AttendanceStats authored(long teacher) { return dao.stats(null,teacher,null); }

    public List<Map<String,Object>> history(long student, YearMonth month, String status, int size, long offset) {
        return dao.history(student,month,status,size,offset);
    }

    public List<Map<String,Object>> changes(long student, long offset) { return dao.changes(student,offset); }

    public List<Row> rows(AttendanceFilter f, boolean summary) {
        try (var stream = dao.rows(f, f.date()==null ? today() : f.date(), summary, f.size(), (f.page()-1L)*f.size())) {
            return stream.toList();
        }
    }

    @Transactional
    public String save(AttendanceFilter f, List<Mark> marks, String email) {
        var teacher = users.findByEmail(email).filter(u -> "ROLE_TEACHER".equals(u.getRole()))
                .orElseThrow(() -> invalid("A teacher login is required."));
        if (f.date()==null || f.date().isAfter(today())) throw invalid("Choose today or an earlier date.");
        var page = new HashMap<Long,Row>();
        rows(f,false).forEach(row -> page.put(row.id(),row));
        var add = new ArrayList<Mark>();
        var change = new ArrayList<Mark>();
        int unmarked = 0;
        for (Mark m : marks) {
            var old = page.remove(m.getStudentId());
            if (old == null || old.version()!=m.getVersion()) throw invalid("The roster has changed. Reload before saving.");
            String note = Objects.toString(m.getRemarks(),"").strip();
            if (note.length()>200) throw invalid("Remarks cannot exceed 200 characters.");
            if (m.getChoice()==null || m.getChoice().isBlank()) {
                if (old.version()!=0 || !note.isEmpty()) throw invalid("Select a status for each remark or saved entry.");
                unmarked++;
                continue;
            }
            if (!STATUSES.contains(m.getChoice())) throw invalid("Select a valid attendance status.");
            if (m.getChoice().equals(old.choice()) && note.equals(Objects.toString(old.remarks(),""))) continue;
            (old.version()==0 ? add : change).add(new Mark(m.getStudentId(),m.getVersion(),m.getChoice(),note));
        }
        if (!page.isEmpty()) throw invalid("The roster has changed. Reload before saving.");
        dao.batch(add,teacher.getId(),f.date(),today(),true);
        dao.batch(change,teacher.getId(),f.date(),today(),false);
        return "Attendance saved. " + (add.size()+change.size()) + " changed · " + unmarked + " unmarked on this page.";
    }

    private BusinessValidationException invalid(String message) {
        return new BusinessValidationException("marks",message);
    }

    @Transactional(readOnly=true)
    public void export(AttendanceFilter f, Writer out) throws IOException {
        CsvWriter.writeRow(out,"From","Through","Student ID","Registration","Name","Counted","Present","Absent","Late",
                "Excused","Attendance","Below threshold","Course filter","Semester filter");
        try (var stream = dao.rows(f,today(),true,limit,0)) {
            var rows = stream.iterator();
            while (rows.hasNext()) {
                var r = rows.next();
                var a = r.stats();
                CsvWriter.writeRow(out,Objects.toString(f.start(),"All"),Objects.toString(f.end(),"All"),
                        ""+r.id(),r.reg(),r.name(),""+a.counted(),""+a.present(),""+a.absent(),""+a.late(),
                        ""+a.excused(),a.display(),a.counted()==0 ? "" : a.below() ? "Yes" : "No",
                        f.course(),Objects.toString(f.semester(),""));
            }
        }
    }
}
