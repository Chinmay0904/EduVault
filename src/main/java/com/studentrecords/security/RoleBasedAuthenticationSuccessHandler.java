package com.studentrecords.security;

import com.studentrecords.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Sends students to their own dashboard and teachers to the records workspace. */
@Component
public class RoleBasedAuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private static final String STUDENT_HOME = "/student/dashboard";
    private static final String STAFF_HOME = "/dashboard";

    private final UserDao users;

    public RoleBasedAuthenticationSuccessHandler(UserDao users) { this.users = users; }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        users.findByEmail(authentication.getName()).ifPresent(user ->
                request.getSession().setAttribute("displayName",user.getFullName()));
        boolean student = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_STUDENT"::equals);
        getRedirectStrategy().sendRedirect(request, response, student ? STUDENT_HOME : STAFF_HOME);
    }
}
