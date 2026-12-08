package com.fintrust.controller;

import com.fintrust.dto.CustomerResponse;
import com.fintrust.dto.UpdateProfileRequest;
import com.fintrust.security.UserPrincipal;
import com.fintrust.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "Customer Profile", description = "View and update logged-in customer profile")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current customer profile")
    public ResponseEntity<CustomerResponse> getMyProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(customerService.getMyProfile(principal.getId()));
    }

    @PutMapping("/me")
    @Operation(summary = "Update current customer profile")
    public ResponseEntity<CustomerResponse> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(customerService.updateMyProfile(principal.getId(), request));
    }
}
