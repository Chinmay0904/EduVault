package com.studentrecords.web;

import com.studentrecords.model.Program;
import com.studentrecords.support.AbstractPostgresTest;
import com.studentrecords.support.TestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WithMockUser(username = "admin@test.local", roles = "TEACHER")
class StudentControllerIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private MockMvc mockMvc;

    private Program program() {
        return programDao.findAll().get(0);
    }

    @Test
    @DisplayName("lists records with pagination metadata")
    void listsRecords() throws Exception {
        studentDao.insert(TestFixtures.student("SR-W-0001", "web1@students.example.edu", program().getId()));

        mockMvc.perform(get("/students").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(view().name("students/list"))
                .andExpect(model().attributeExists("page", "sorter", "links", "departments"))
                .andExpect(content().string(containsString("SR-W-0001")));
    }

    @Test
    @DisplayName("creates a student through the form and redirects to the detail page")
    void createsThroughForm() throws Exception {
        Program program = program();

        mockMvc.perform(post("/students").with(csrf())
                        .param("registrationNumber", "SR-W-0100")
                        .param("firstName", "Nadia")
                        .param("lastName", "Silva")
                        .param("email", "nadia.silva@students.example.edu")
                        .param("phone", "+1 555 0101")
                        .param("dateOfBirth", "2001-02-03")
                        .param("departmentId", String.valueOf(program.getDepartmentId()))
                        .param("programId", String.valueOf(program.getId()))
                        .param("academicYear", "2024-2025")
                        .param("semester", "2")
                        .param("admissionDate", "2024-09-01")
                        .param("status", "ACTIVE")
                        .param("city", "Springfield"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/students/*")); // matches /students/{id}

        org.assertj.core.api.Assertions.assertThat(studentDao.findByRegistrationNumber("SR-W-0100")).isPresent();
    }

    @Test
    @DisplayName("re-renders the form with field errors on invalid input")
    void invalidInputReturnsFormWithErrors() throws Exception {
        Program program = program();

        mockMvc.perform(post("/students").with(csrf())
                        .param("registrationNumber", "")
                        .param("firstName", "")
                        .param("lastName", "Silva")
                        .param("email", "not-an-email")
                        .param("phone", "+1 555 0101")
                        .param("dateOfBirth", "2001-02-03")
                        .param("departmentId", String.valueOf(program.getDepartmentId()))
                        .param("programId", String.valueOf(program.getId()))
                        .param("academicYear", "2024-2025")
                        .param("semester", "12")
                        .param("admissionDate", "2024-09-01")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(view().name("students/form"))
                .andExpect(model().attributeHasFieldErrors("form", "registrationNumber", "firstName", "email", "semester"));
    }

    @Test
    @DisplayName("duplicate registration number is reported on the form field")
    void duplicateRegistrationIsReportedOnField() throws Exception {
        Program program = program();
        studentDao.insert(TestFixtures.student("SR-W-0200", "taken@students.example.edu", program.getId()));

        mockMvc.perform(post("/students").with(csrf())
                        .param("registrationNumber", "SR-W-0200")
                        .param("firstName", "Nadia")
                        .param("lastName", "Silva")
                        .param("email", "free@students.example.edu")
                        .param("phone", "+1 555 0101")
                        .param("dateOfBirth", "2001-02-03")
                        .param("departmentId", String.valueOf(program.getDepartmentId()))
                        .param("programId", String.valueOf(program.getId()))
                        .param("academicYear", "2024-2025")
                        .param("semester", "2")
                        .param("admissionDate", "2024-09-01")
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(view().name("students/form"))
                .andExpect(model().attributeHasFieldErrors("form", "registrationNumber"))
                .andExpect(content().string(containsString("already assigned to another student")));
    }

    @Test
    @DisplayName("shows the student profile page")
    void showsStudentDetails() throws Exception {
        Program program = program();
        long id = studentDao.insert(TestFixtures.student("SR-W-0300", "details@students.example.edu", program.getId()));

        mockMvc.perform(get("/students/" + id))
                .andExpect(status().isOk())
                .andExpect(view().name("students/view"))
                .andExpect(model().attribute("student", hasProperty("registrationNumber", org.hamcrest.Matchers.is("SR-W-0300"))))
                .andExpect(content().string(containsString("Avery Nakamura")));
    }

    @Test
    @DisplayName("edits an existing record")
    void editsStudent() throws Exception {
        Program program = program();
        long id = studentDao.insert(TestFixtures.student("SR-W-0400", "edit@students.example.edu", program.getId()));

        mockMvc.perform(post("/students/" + id).with(csrf())
                        .param("registrationNumber", "SR-W-0400")
                        .param("firstName", "Avery")
                        .param("lastName", "Changed")
                        .param("email", "edit@students.example.edu")
                        .param("phone", "+1 555 0101")
                        .param("dateOfBirth", "2002-03-14")
                        .param("departmentId", String.valueOf(program.getDepartmentId()))
                        .param("programId", String.valueOf(program.getId()))
                        .param("academicYear", "2024-2025")
                        .param("semester", "4")
                        .param("admissionDate", "2024-09-01")
                        .param("status", "INACTIVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/students/" + id));

        var updated = studentDao.findById(id).orElseThrow();
        org.assertj.core.api.Assertions.assertThat(updated.getLastName()).isEqualTo("Changed");
        org.assertj.core.api.Assertions.assertThat(updated.getSemester()).isEqualTo(4);
    }

    @Test
    @DisplayName("deactivates and reactivates a student record")
    void togglesStudentStatus() throws Exception {
        Program program = program();
        long id = studentDao.insert(TestFixtures.student("SR-W-0550", "status@students.example.edu", program.getId()));

        mockMvc.perform(post("/students/" + id + "/status").with(csrf())
                        .param("status", "INACTIVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/students/" + id));

        org.assertj.core.api.Assertions.assertThat(studentDao.findById(id).orElseThrow().getStatus())
                .isEqualTo(com.studentrecords.model.StudentStatus.INACTIVE);

        mockMvc.perform(post("/students/" + id + "/status").with(csrf())
                        .param("status", "ACTIVE"))
                .andExpect(status().is3xxRedirection());

        org.assertj.core.api.Assertions.assertThat(studentDao.findById(id).orElseThrow().getStatus())
                .isEqualTo(com.studentrecords.model.StudentStatus.ACTIVE);
    }

    @Test
    @DisplayName("deletes after confirmation")
    void deletesStudent() throws Exception {
        Program program = program();
        long id = studentDao.insert(TestFixtures.student("SR-W-0500", "delete@students.example.edu", program.getId()));

        mockMvc.perform(post("/students/" + id + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/students"));

        org.assertj.core.api.Assertions.assertThat(studentDao.findById(id)).isEmpty();
    }

    @Test
    @DisplayName("exports CSV with the active filters applied")
    void exportsCsv() throws Exception {
        Program program = program();
        studentDao.insert(TestFixtures.student("SR-W-0600", "csv1@students.example.edu", program.getId()));
        studentDao.insert(TestFixtures.student("SR-W-0601", "csv2@students.example.edu", program.getId(),
                com.studentrecords.model.StudentStatus.INACTIVE, "2024-2025", 3, "Ines", "Petrova"));

        String csv = mockMvc.perform(get("/students/export.csv").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(csv)
                .contains("Registration Number")
                .contains("SR-W-0600")
                .doesNotContain("SR-W-0601");
    }

    @Test
    @DisplayName("missing records render the 404 page or a JSON problem detail")
    void missingRecordReturns404() throws Exception {
        mockMvc.perform(get("/students/987654"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Student not found")));

        mockMvc.perform(get("/students/987654").accept(org.springframework.http.MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("No student record was found")));
    }

    @Test
    @DisplayName("invalid filter values return HTTP 400 instead of a server error")
    void invalidFilterReturns400() throws Exception {
        mockMvc.perform(get("/students").param("status", "NOT_REAL"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Invalid filter values")));
    }

    @Test
    @DisplayName("empty result sets render the empty state")
    void emptyResultsRenderEmptyState() throws Exception {
        mockMvc.perform(get("/students").param("q", "no-such-student-anywhere"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No students match these filters")));
    }
}
