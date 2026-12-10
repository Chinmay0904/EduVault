package com.studentrecords.security;

import com.studentrecords.dao.UserDao;
import com.studentrecords.model.AppUser;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads teacher and student accounts from PostgreSQL for Spring Security. */
@Service
public class DbUserDetailsService implements UserDetailsService {

    private final UserDao userDao;

    public DbUserDetailsService(UserDao userDao) {
        this.userDao = userDao;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        AppUser user = userDao.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No administrator account for " + email));
        return User.withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .authorities(user.getRole())
                .disabled(!user.isEnabled())
                .build();
    }
}
