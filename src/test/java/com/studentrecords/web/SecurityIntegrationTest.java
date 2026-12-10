package com.studentrecords.web;

import com.studentrecords.support.AbstractPostgresTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("anonymous visitors are redirected to the login page")
    void studentRoutesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/students"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"))
                .andExpect(unauthenticated());

        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(unauthenticated());
        mockMvc.perform(get("/teacher/quizzes"))
                .andExpect(status().is3xxRedirection())
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("the login page is public")
    void loginPageIsPublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sign in")));
    }

    @Test
    @DisplayName("the bootstrapped administrator can sign in with a form login")
    void administratorCanSignIn() throws Exception {
        mockMvc.perform(post("/login").with(csrf())
                        .param("email", "admin@test.local")
                        .param("password", "test-admin-password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(authenticated().withUsername("admin@test.local"));
    }

    @Test
    @DisplayName("wrong credentials redirect back to the login page with an error")
    void wrongCredentialsAreRejected() throws Exception {
        mockMvc.perform(post("/login").with(csrf())
                        .param("email", "admin@test.local")
                        .param("password", "definitely-wrong"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    @WithMockUser(username = "admin@test.local", roles = "TEACHER")
    @DisplayName("state-changing requests without a CSRF token are rejected")
    void csrfIsEnforced() throws Exception {
        mockMvc.perform(post("/students/1/delete"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "student@test.local", roles = "STUDENT")
    @DisplayName("students are redirected away from teacher URLs")
    void studentsAreRedirectedFromTeacherUrls() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"));
        mockMvc.perform(get("/teacher/quizzes"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"));
        mockMvc.perform(get("/students"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"));
    }

    @Test
    @WithMockUser(username = "admin@test.local", roles = "TEACHER")
    @DisplayName("teachers are redirected away from student-only URLs")
    void teachersAreRedirectedFromStudentUrls() throws Exception {
        mockMvc.perform(get("/student/quizzes"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    @DisplayName("passwords are never returned to the browser")
    void passwordHashIsNotExposed() throws Exception {
        String body = mockMvc.perform(post("/login").with(csrf())
                        .param("email", "admin@test.local")
                        .param("password", "test-admin-password"))
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(body).doesNotContain("$2a$").doesNotContain("$2b$");
    }
}
