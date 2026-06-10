package com.forwardos.config;

import com.forwardos.domain.Tenant;
import com.forwardos.domain.User;
import com.forwardos.domain.enums.UserRole;
import com.forwardos.repository.TenantRepository;
import com.forwardos.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

@Configuration
public class DemoDataLoader {

    @Bean
    public CommandLineRunner createDemoUser(Environment env,
                                           TenantRepository tenantRepository,
                                           UserRepository userRepository,
                                           PasswordEncoder passwordEncoder) {
        return args -> {
            String create = env.getProperty("CREATE_DEMO_USER");
            if (create == null || !Boolean.parseBoolean(create)) return;

            String tenantSlug = "gebmaat-local";
            Optional<Tenant> tOpt = tenantRepository.findBySlug(tenantSlug);
            Tenant tenant = tOpt.orElseGet(() -> {
                Tenant t = Tenant.builder().name("gebmaat (local)").slug(tenantSlug).build();
                return tenantRepository.save(t);
            });

            String demoEmail = "demo@gebmaat.local";
            if (!userRepository.existsByTenantIdAndEmail(tenant.getId(), demoEmail)) {
                User u = User.builder()
                        .tenant(tenant)
                        .email(demoEmail)
                        .passwordHash(passwordEncoder.encode("password"))
                        .role(UserRole.ADMIN)
                        .firstName("Demo")
                        .lastName("User")
                        .build();
                userRepository.save(u);
            }
        };
    }
}

