package com.studentrecords.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * A signed-in student who opens a teacher URL is sent back to their portal instead of
 * seeing a raw 403; teachers who open a student-only URL go back to the dashboard.
 */
@Component
public class RoleAwareAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException, ServletException {
        Authentication authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        boolean student = authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_STUDENT"::equals);
        // Oversized multipart requests can be rejected before MVC sees the form token.
        if (!student && request.getServletPath().equals("/students/import") && "POST".equals(request.getMethod())) {
            response.sendRedirect(request.getContextPath() + "/students?uploadRejected=true");
            return;
        }
        String target = student ? "/student/dashboard" : "/dashboard";
        response.sendRedirect(request.getContextPath() + target);
    }
}
