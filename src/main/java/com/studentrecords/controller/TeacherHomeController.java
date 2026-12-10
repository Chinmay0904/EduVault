package com.studentrecords.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** /teacher is the guarded teacher namespace; its home is the dashboard. */
@Controller
public class TeacherHomeController {

    @GetMapping("/teacher")
    public String home() {
        return "redirect:/dashboard";
    }
}
