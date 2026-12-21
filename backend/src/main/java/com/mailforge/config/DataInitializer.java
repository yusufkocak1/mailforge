package com.mailforge.config;

import com.mailforge.user.AppUser;
import com.mailforge.user.AppUserRepository;
import com.mailforge.user.UserRole;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
public class DataInitializer implements ApplicationRunner {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final MailForgeProperties properties;

    public DataInitializer(AppUserRepository users, PasswordEncoder passwordEncoder, MailForgeProperties properties) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(UserRole.SUPER_ADMIN)) {
            return;
        }
        String password = properties.superadminPassword();
        if (password == null || password.isBlank()) {
            log.warn("no super admin exists and SUPERADMIN_PASSWORD is empty; panel login is impossible until it is set");
            return;
        }
        AppUser admin = new AppUser();
        admin.setEmail(properties.superadminEmail().trim().toLowerCase(Locale.ROOT));
        admin.setFullName("Platform Admin");
        admin.setRole(UserRole.SUPER_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        users.save(admin);
        log.info("super admin {} created", admin.getEmail());
    }
}
