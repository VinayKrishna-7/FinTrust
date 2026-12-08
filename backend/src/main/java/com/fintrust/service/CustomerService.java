package com.fintrust.service;

import com.fintrust.dto.CustomerResponse;
import com.fintrust.dto.UpdateProfileRequest;
import com.fintrust.entity.Customer;
import com.fintrust.exception.InvalidOperationException;
import com.fintrust.exception.ResourceNotFoundException;
import com.fintrust.repository.CustomerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final AuditService auditService;

    public CustomerService(CustomerRepository customerRepository, AuditService auditService) {
        this.customerRepository = customerRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public CustomerResponse getMyProfile(Long userId) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        return toResponse(customer);
    }

    @Transactional(rollbackFor = Exception.class)
    public CustomerResponse updateMyProfile(Long userId, UpdateProfileRequest request) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        if (!customer.getPhone().equals(request.phone()) && customerRepository.existsByPhone(request.phone())) {
            throw new InvalidOperationException("Phone number is already in use");
        }

        customer.setFirstName(request.firstName());
        customer.setLastName(request.lastName());
        customer.setPhone(request.phone());
        customer.setAddress(request.address());
        customer.setDateOfBirth(request.dateOfBirth());

        Customer saved = customerRepository.save(customer);
        auditService.log(customer.getUser().getUsername(), "PROFILE_UPDATED", "CUSTOMER",
                String.valueOf(saved.getId()), "Customer updated personal profile");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> getAllCustomers(Pageable pageable) {
        return customerRepository.findAll(pageable).map(this::toResponse);
    }

    public CustomerResponse toResponse(Customer c) {
        return new CustomerResponse(
                c.getId(),
                c.getUser().getId(),
                c.getUser().getUsername(),
                c.getUser().getEmail(),
                c.getFirstName(),
                c.getLastName(),
                c.getPhone(),
                c.getAddress(),
                c.getDateOfBirth(),
                c.isKycVerified(),
                c.getCreatedAt()
        );
    }
}
