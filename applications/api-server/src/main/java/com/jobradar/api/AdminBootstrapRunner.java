package com.jobradar.api;

import com.jobradar.identity.IdentityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final IdentityService identity;
    private final String email;
    private final String password;

    public AdminBootstrapRunner(
            IdentityService identity,
            @Value("${jobradar.bootstrap.admin-email:}") String email,
            @Value("${jobradar.bootstrap.admin-password:}") String password) {
        this.identity = identity;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        boolean emailConfigured = email != null && !email.isBlank();
        boolean passwordConfigured = password != null && !password.isBlank();
        if (!emailConfigured && !passwordConfigured) {
            return;
        }
        if (!emailConfigured || !passwordConfigured) {
            throw new IllegalStateException(
                    "Both bootstrap admin email and password must be configured");
        }
        if (identity.bootstrapAdmin(email, password)) {
            log.info("Bootstrap admin account created");
        }
    }
}
