package com.studentrecords.service;

import com.studentrecords.dto.ImportPreview;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.support.*;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;

class StudentImportIntegrationTest extends AbstractPostgresTest {
    @Autowired StudentImportService imports;
    @Autowired Validator validator;

    private String row(String reg, String email) {
        var course = anyProgram();
        return reg + ",Zoë,García," + email + ",'+1 555 0100,2002-03-14," + course.getDepartmentName()
                + "," + course.getProgramCode() + ",2024-2025,3,2024-09-01,ACTIVE,\"12, \"\"Campus\"\"\nRoad\",Pune,State,411001,,";
    }

    private byte[] csv(String... rows) {
        return ("\ufeff" + String.join(",",CsvExportService.HEADERS) + "\r\n\r\n" + String.join("\r\n",rows))
                .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void previewDoesNotWriteAndConfirmationRejectsReplay() {
        String line = row("IMP-001","zoe@example.edu");
        var bytes = csv(line,line,line.replace("2002-03-14","not-a-date"),line.replace(",3,",",12,"));
        ImportPreview preview = imports.preview(bytes,false);
        assertThat(preview.count("CREATE")).isOne();
        assertThat(preview.count("INVALID")).isEqualTo(3);
        assertThat(studentDao.countAll()).isZero();
        imports.confirm(bytes,preview);
        var student = studentDao.findByEmail("zoe@example.edu").orElseThrow();
        assertThat(student.getAddressLine1()).isEqualTo("12, \"Campus\"\nRoad");
        assertThat(student.getFirstName()).isEqualTo("Zoë");
        assertThat(student.getPhone()).isEqualTo("+1 555 0100");
        assertThatThrownBy(() -> imports.confirm(bytes,preview)).isInstanceOf(BusinessValidationException.class);
        assertThat(studentDao.countAll()).isOne();
    }

    @Test
    void skipAndUpdatePreserveKeysAndBlankOptionalValues() {
        long id = studentDao.insert(TestFixtures.student("IMP-001","zoe@example.edu",anyProgram().getId()));
        var bytes = csv(row("IMP-001","ZOE@example.edu").replace(",Pune,",",,"));
        assertThat(imports.preview(bytes,false).count("SKIP")).isOne();
        imports.confirm(bytes,imports.preview(bytes,true));
        var updated = studentDao.findById(id).orElseThrow();
        assertThat(updated.getFirstName()).isEqualTo("Zoë");
        assertThat(updated.getCity()).isEqualTo("Springfield");
    }

    @Test
    void crossStudentConflictsAndRepeatedTargetsAreInvalid() {
        studentDao.insert(TestFixtures.student("IMP-001","one@example.edu",anyProgram().getId()));
        studentDao.insert(TestFixtures.student("IMP-002","two@example.edu",anyProgram().getId()));
        var bytes = csv(row("IMP-001","two@example.edu"),row("IMP-001","other@example.edu"),
                row("IMP-003","one@example.edu"));
        assertThat(imports.preview(bytes,true).count("INVALID")).isEqualTo(2);
    }

    @Test
    void invalidHeadersEncodingQuotesAndLimits() {
        for (byte[] bytes : new byte[][]{new byte[0],new byte[]{(byte)255},"Email,Email".getBytes(),csv("\"unfinished")}) {
            assertThatThrownBy(() -> imports.preview(bytes,false)).isInstanceOf(BusinessValidationException.class);
        }
        assertThatThrownBy(() -> imports.checkFile("big.csv",6000000)).isInstanceOf(BusinessValidationException.class);
        var small = new StudentImportService(validator,studentDao,programDao,1,1);
        assertThatThrownBy(() -> small.preview(csv("row","row"),false)).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void databaseFailureRollsBackInsertsAndUpdates() {
        studentDao.insert(TestFixtures.student("IMP-001","one@example.edu",anyProgram().getId()));
        var bytes = csv(row("IMP-002","two@example.edu"),row("IMP-001","one@example.edu"));
        var preview = imports.preview(bytes,true);
        // The disposable test schema rejects the second batch after the insert has succeeded.
        jdbcTemplate.execute("ALTER TABLE students ADD CONSTRAINT test_import_failure CHECK (registration_number <> 'IMP-001' OR city <> 'Pune')");
        try {
            assertThatThrownBy(() -> imports.confirm(bytes,preview))
                    .isInstanceOf(org.springframework.dao.DataAccessException.class);
            assertThat(studentDao.countAll()).isOne();
            assertThat(studentDao.findByRegistrationNumber("IMP-001").orElseThrow().getCity()).isEqualTo("Springfield");
        } finally {
            jdbcTemplate.execute("ALTER TABLE students DROP CONSTRAINT test_import_failure");
        }
    }

    @Test
    void staleUpdateRollsBackWholePlan() {
        long id = studentDao.insert(TestFixtures.student("IMP-001","one@example.edu",anyProgram().getId()));
        var bytes = csv(row("IMP-002","two@example.edu"),row("IMP-001","one@example.edu"));
        var plan = imports.preview(bytes,true);
        jdbcTemplate.update("UPDATE students SET city='New town',updated_at=clock_timestamp() WHERE id=?",id);
        assertThatThrownBy(() -> imports.confirm(bytes,plan)).isInstanceOf(BusinessValidationException.class);
        assertThat(studentDao.countAll()).isOne();
        assertThat(studentDao.findById(id).orElseThrow().getCity()).isEqualTo("New town");
    }
}
