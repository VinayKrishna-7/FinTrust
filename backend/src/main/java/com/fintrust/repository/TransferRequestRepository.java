package com.fintrust.repository;

import com.fintrust.entity.TransferRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TransferRequestRepository extends JpaRepository<TransferRequest, Long> {
    Optional<TransferRequest> findByIdempotencyKey(String idempotencyKey);
}
