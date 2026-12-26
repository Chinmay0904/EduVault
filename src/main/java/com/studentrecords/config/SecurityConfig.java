package com.studentrecords.config;

import com.studentrecords.security.RoleAwareAccessDeniedHandler;
import com.studentrecords.security.RoleBasedAuthenticationSuccessHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Session-based authentication with two workspaces.
 *
 * <ul>
 *   <li>Teacher accounts manage students, quizzes and analytics.</li>
 *   <li>Student accounts can only reach their own profile, quizzes and results.</li>
 *   <li>Student registration is public; teacher registration needs an invite code.</li>
 *   <li>Sign-in posts the email as the username.</li>
 *   <li>CSRF protection is enabled and enforced on all state-changing requests.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
            "/login", "/register", "/css/**", "/js/**", "/vendor/**", "/images/**", "/favicon.ico",
            "/error", "/actuator/health", "/actuator/health/**"
    };

    private final RoleBasedAuthenticationSuccessHandler successHandler;
    private final RoleAwareAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(RoleBasedAuthenticationSuccessHandler successHandler,
                          RoleAwareAccessDeniedHandler accessDeniedHandler) {
        this.successHandler = successHandler;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers("/teacher/**", "/attendance", "/attendance/**", "/dashboard", "/students", "/students/**")
                        .hasRole("TEACHER")
                        .requestMatchers("/student/**").hasRole("STUDENT")
                        .requestMatchers("/profile", "/profile/**").authenticated()
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(successHandler)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        // POST /logout is the default when CSRF protection is enabled.
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedHandler(accessDeniedHandler))
                .sessionManagement(session -> session
                        .sessionFixation(fixation -> fixation.migrateSession())
                        .invalidSessionUrl("/login?expired")
                        .maximumSessions(3))
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(contentType -> {
                        }))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/actuator/health"));

        return http.build();
    }
}
