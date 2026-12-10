package com.studentrecords.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Serves the sign-in page and sends each authenticated account to its own workspace. */
@Controller
public class AuthController {

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String error,
                        @RequestParam(required = false) String logout,
                        @RequestParam(required = false) String expired,
                        @RequestParam(required = false) String registered,
                        Authentication authentication,
                        Model model) {
        if (isAuthenticated(authentication)) {
            return "redirect:" + homeFor(authentication);
        }
        model.addAttribute("loginError", error != null);
        model.addAttribute("logoutMessage", logout != null);
        model.addAttribute("expiredMessage", expired != null);
        model.addAttribute("registeredMessage", registered != null);
        return "auth/login";
    }

    @GetMapping("/")
    public String root(Authentication authentication) {
        if (isAuthenticated(authentication)) {
            return "redirect:" + homeFor(authentication);
        }
        return "redirect:/login";
    }

    private static boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private static String homeFor(Authentication authentication) {
        boolean student = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_STUDENT"::equals);
        return student ? "/student/dashboard" : "/dashboard";
    }
}
