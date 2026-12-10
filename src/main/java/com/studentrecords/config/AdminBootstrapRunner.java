package com.studentrecords.config;

import com.studentrecords.dao.UserDao;
import com.studentrecords.model.AppUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first teacher account when the {@code app_users} table is empty.
 * Teacher self-registration is separate and requires an invite code.
 * Credentials come from ADMIN_EMAIL / ADMIN_PASSWORD; nothing is hardcoded for production.
 */
@Component
@Order(1)
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private static final int MINIMUM_PASSWORD_LENGTH = 8;

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public AdminBootstrapRunner(UserDao userDao, PasswordEncoder passwordEncoder, AppProperties properties) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userDao.count() > 0) {
            return;
        }
        String email = properties.getAdmin().getEmail();
        String password = properties.getAdmin().getPassword();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.warn("No teacher account exists and ADMIN_EMAIL/ADMIN_PASSWORD are not set. "
                    + "Set both environment variables and restart to create the first login.");
            return;
        }
        if (password.length() < MINIMUM_PASSWORD_LENGTH) {
            log.warn("ADMIN_PASSWORD is shorter than {} characters. Use a longer secret in production.",
                    MINIMUM_PASSWORD_LENGTH);
        }
        AppUser user = new AppUser();
        user.setEmail(email.trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFullName("System Teacher");
        user.setRole("ROLE_TEACHER");
        user.setEnabled(true);
        userDao.insert(user);
        log.info("Created the initial teacher account for {}", user.getEmail());
    }
}
