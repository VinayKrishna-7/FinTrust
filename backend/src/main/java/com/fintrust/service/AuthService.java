package com.fintrust.service;

import com.fintrust.dto.AuthResponse;
import com.fintrust.dto.LoginRequest;
import com.fintrust.dto.RegisterRequest;
import com.fintrust.entity.*;
import com.fintrust.exception.InvalidOperationException;
import com.fintrust.repository.CustomerRepository;
import com.fintrust.repository.RoleRepository;
import com.fintrust.repository.UserRepository;
import com.fintrust.security.JwtService;
import com.fintrust.security.UserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional(rollbackFor = Exception.class)
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new InvalidOperationException("Username already taken: " + request.username());
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new InvalidOperationException("Email already registered: " + request.email());
        }
        if (customerRepository.existsByPhone(request.phone())) {
            throw new InvalidOperationException("Phone number already registered");
        }

        Role customerRole = roleRepository.findByName(RoleName.ROLE_CUSTOMER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_CUSTOMER)));

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRoles(Set.of(customerRole));
        User savedUser = userRepository.save(user);

        Customer customer = new Customer();
        customer.setUser(savedUser);
        customer.setFirstName(request.firstName());
        customer.setLastName(request.lastName());
        customer.setPhone(request.phone());
        customer.setAddress(request.address());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setKycVerified(true);
        customerRepository.save(customer);

        UserPrincipal principal = new UserPrincipal(savedUser);
        String token = jwtService.generateToken(principal);
        auditService.log(savedUser.getUsername(), "USER_REGISTERED", "USER",
                String.valueOf(savedUser.getId()), "Customer profile created");

        return new AuthResponse(token, "Bearer", savedUser.getId(),
                savedUser.getUsername(), savedUser.getEmail(), principal.getRoleNames());
    }

    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        String token = jwtService.generateToken(principal);
        auditService.log(principal.getUsername(), "USER_LOGIN", "USER",
                String.valueOf(principal.getId()), "Authenticated via JWT");

        return new AuthResponse(token, "Bearer", principal.getId(),
                principal.getUsername(), principal.getEmail(), principal.getRoleNames());
    }
}
