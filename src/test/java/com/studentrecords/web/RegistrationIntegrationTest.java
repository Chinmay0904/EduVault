package com.studentrecords.web;

import com.studentrecords.dto.RegistrationForm;
import com.studentrecords.exception.BusinessValidationException;
import com.studentrecords.service.RegistrationService;
import com.studentrecords.support.AbstractPostgresTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegistrationIntegrationTest extends AbstractPostgresTest {
    @Autowired
    private RegistrationService registration;

    private RegistrationForm student(String email) {
        var form = new RegistrationForm();
        form.setFullName("Maya Rao");
        form.setDateOfBirth(LocalDate.of(2003, 4, 9));
        form.setEmail(email);
        form.setPassword(java.util.UUID.randomUUID().toString());
        form.setConfirmPassword(form.getPassword());
        return form;
    }

    @Test
    void simultaneousRegistrationsCreateUniqueLinkedRecords() throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> registration.register(student("first@example.edu")));
            var second = pool.submit(() -> registration.register(student("second@example.edu")));
            var one = studentDao.findById(first.get().getStudentId()).orElseThrow();
            var two = studentDao.findById(second.get().getStudentId()).orElseThrow();
            assertThat(one.getRegistrationNumber()).matches("STU-[0-9]{4}-[0-9]{4,}")
                    .isNotEqualTo(two.getRegistrationNumber());
        }
        assertThatThrownBy(() -> registration.register(student("FIRST@example.edu")))
                .isInstanceOf(BusinessValidationException.class);
        assertThat(studentDao.countAll()).isEqualTo(2);
    }
}
