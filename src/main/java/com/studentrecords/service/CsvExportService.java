package com.studentrecords.service;

import com.studentrecords.config.AppProperties;
import com.studentrecords.dao.StudentDao;
import com.studentrecords.dto.StudentFilter;
import com.studentrecords.model.Student;
import com.studentrecords.util.CsvWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.Writer;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** Streams the current filtered result set to CSV. */
@Service
public class CsvExportService {

    public static final String[] HEADERS = {
            "Registration Number", "First Name", "Last Name", "Email", "Phone", "Date of Birth",
            "Degree", "Course", "Academic Year", "Semester", "Admission Date", "Status",
            "Address", "City", "State", "Postal Code", "Created At", "Updated At"
    };

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneOffset.UTC);

    private final StudentDao studentDao;
    private final AppProperties properties;

    public CsvExportService(StudentDao studentDao, AppProperties properties) {
        this.studentDao = studentDao;
        this.properties = properties;
    }

    /** Writes the filtered rows to the supplied writer. Returns the number of data rows written. */
    @Transactional(readOnly = true)
    public int export(StudentFilter filter, Writer writer) throws IOException {
        filter.normalize();
        int count = 0;
        try (var rows = studentDao.streamForExport(filter, properties.getExport().getMaxRows())) {
            CsvWriter.writeRow(writer, HEADERS);
            var iterator = rows.iterator();
            while (iterator.hasNext()) {
                Student student = iterator.next();
                count++;
                CsvWriter.writeRow(writer,
                        student.getRegistrationNumber(),
                        student.getFirstName(),
                        student.getLastName(),
                        student.getEmail(),
                        student.getPhone(),
                        student.getDateOfBirth() == null ? "" : student.getDateOfBirth().toString(),
                        student.getDepartmentName(),
                        student.getProgramName(),
                        student.getAcademicYear(),
                        student.getSemester() == null ? "" : student.getSemester().toString(),
                        student.getAdmissionDate() == null ? "" : student.getAdmissionDate().toString(),
                        student.getStatus() == null ? "" : student.getStatus().name(),
                        student.getAddressLine1(),
                        student.getCity(),
                        student.getState(),
                        student.getPostalCode(),
                        student.getCreatedAt() == null ? "" : TIMESTAMP.format(student.getCreatedAt()),
                        student.getUpdatedAt() == null ? "" : TIMESTAMP.format(student.getUpdatedAt()));
            }
        }
        writer.flush();
        return count;
    }
}
