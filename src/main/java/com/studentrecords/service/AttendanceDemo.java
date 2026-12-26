package com.studentrecords.service;

import com.studentrecords.dao.AttendanceDao;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("dev & !prod")
@Order(3)
@ConditionalOnProperty(prefix="app",name="seed-demo-data",havingValue="true")
public record AttendanceDemo(AttendanceDao dao, AttendanceService service, DemoDataSeeder students) implements ApplicationRunner {
    @Override public void run(ApplicationArguments args) {
        if (students.generatedThisRun()) dao.seed(service.today());
    }
}
