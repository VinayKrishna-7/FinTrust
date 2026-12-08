package com.fintrust.config;

import com.fintrust.entity.Role;
import com.fintrust.entity.RoleName;
import com.fintrust.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    CommandLineRunner seedRoles(RoleRepository roleRepository) {
        return args -> {
            ensureRole(roleRepository, RoleName.ROLE_CUSTOMER);
            ensureRole(roleRepository, RoleName.ROLE_BANK_EMPLOYEE);
            ensureRole(roleRepository, RoleName.ROLE_ADMIN);
        };
    }

    private void ensureRole(RoleRepository repo, RoleName name) {
        repo.findByName(name).orElseGet(() -> repo.save(new Role(name)));
    }
}
