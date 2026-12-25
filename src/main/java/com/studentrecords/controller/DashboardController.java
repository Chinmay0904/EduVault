package com.studentrecords.controller;

import com.studentrecords.model.DashboardView;
import com.studentrecords.service.DashboardService;
import com.studentrecords.service.QuizService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Overview page backed by live aggregate queries. */
@Controller
public class DashboardController {

    private final DashboardService dashboardService;

    private final QuizService quizzes;

    public DashboardController(DashboardService dashboardService, QuizService quizzes) {
        this.quizzes = quizzes;
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        DashboardView view = dashboardService.load();
        model.addAttribute("summary", quizzes.classSummary());
        model.addAttribute("activity", quizzes.recentAttempts(4));
        model.addAttribute("view", view);
        model.addAttribute("stats", view.stats());
        return "dashboard/index";
    }
}
