package com.fintrust.config;

import com.fintrust.entity.*;
import com.fintrust.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.Set;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    CommandLineRunner seedDefaultData(
            RoleRepository roleRepository,
            UserRepository userRepository,
            CustomerRepository customerRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder) {
        return args -> {
            Role customerRole = ensureRole(roleRepository, RoleName.ROLE_CUSTOMER);
            Role employeeRole = ensureRole(roleRepository, RoleName.ROLE_BANK_EMPLOYEE);
            Role adminRole = ensureRole(roleRepository, RoleName.ROLE_ADMIN);

            if (!userRepository.existsByUsername("admin")) {
                User admin = createUser(userRepository, passwordEncoder,
                        "admin", "admin@fintrust.bank", "Admin@123", Set.of(adminRole));
                createCustomer(customerRepository, admin, "System", "Administrator", "+1-800-000-0001");
            }

            if (!userRepository.existsByUsername("employee")) {
                User emp = createUser(userRepository, passwordEncoder,
                        "employee", "employee@fintrust.bank", "Employee@123", Set.of(employeeRole));
                createCustomer(customerRepository, emp, "Bank", "Officer", "+1-800-000-0002");
            }

            if (!userRepository.existsByUsername("alice")) {
                User alice = createUser(userRepository, passwordEncoder,
                        "alice", "alice@example.com", "Alice@123", Set.of(customerRole));
                Customer c = createCustomer(customerRepository, alice, "Alice", "Morgan", "+1-555-010-1001");
                createAccount(accountRepository, c, "FT1000000001", AccountType.SAVINGS, new BigDecimal("5000.00"));
                createAccount(accountRepository, c, "FT1000000002", AccountType.CURRENT, new BigDecimal("2500.00"));
            }

            if (!userRepository.existsByUsername("bob")) {
                User bob = createUser(userRepository, passwordEncoder,
                        "bob", "bob@example.com", "Bob@123", Set.of(customerRole));
                Customer c = createCustomer(customerRepository, bob, "Bob", "Carter", "+1-555-010-2002");
                createAccount(accountRepository, c, "FT2000000001", AccountType.SAVINGS, new BigDecimal("3000.00"));
            }
        };
    }

    private Role ensureRole(RoleRepository repo, RoleName name) {
        return repo.findByName(name).orElseGet(() -> repo.save(new Role(name)));
    }

    private User createUser(UserRepository repo, PasswordEncoder encoder,
                            String username, String email, String rawPass, Set<Role> roles) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(rawPass));
        u.setRoles(roles);
        return repo.save(u);
    }

    private Customer createCustomer(CustomerRepository repo, User user, String first, String last, String phone) {
        Customer c = new Customer();
        c.setUser(user);
        c.setFirstName(first);
        c.setLastName(last);
        c.setPhone(phone);
        c.setAddress("100 FinTrust Plaza, New York, NY");
        c.setKycVerified(true);
        return repo.save(c);
    }

    private void createAccount(AccountRepository repo, Customer customer, String number,
                               AccountType type, BigDecimal balance) {
        if (!repo.existsByAccountNumber(number)) {
            Account a = new Account();
            a.setAccountNumber(number);
            a.setCustomer(customer);
            a.setAccountType(type);
            a.setBalance(balance);
            a.setCurrency("USD");
            a.setStatus(AccountStatus.ACTIVE);
            repo.save(a);
        }
    }
}
