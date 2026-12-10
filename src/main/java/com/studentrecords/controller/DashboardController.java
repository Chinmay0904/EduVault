package com.studentrecords.controller;

import com.studentrecords.model.DashboardView;
import com.studentrecords.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Overview page backed by live aggregate queries. */
@Controller
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        DashboardView view = dashboardService.load();
        model.addAttribute("view", view);
        model.addAttribute("stats", view.stats());
        return "dashboard/index";
    }
}
