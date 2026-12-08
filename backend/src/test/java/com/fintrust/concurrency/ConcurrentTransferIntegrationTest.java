package com.fintrust.concurrency;

import com.fintrust.dto.TransferRequestDto;
import com.fintrust.dto.TransferResponse;
import com.fintrust.entity.*;
import com.fintrust.repository.*;
import com.fintrust.security.UserPrincipal;
import com.fintrust.service.TransferService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrentTransferIntegrationTest {

    @Autowired private TransferService transferService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private TransferRequestRepository transferRequestRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AuditLogRepository auditLogRepository;

    private UserPrincipal alicePrincipal;
    private UserPrincipal bobPrincipal;
    private String aliceAccNum;
    private String bobAccNum;

    @BeforeEach
    void setup() {
        notificationRepository.deleteAll();
        auditLogRepository.deleteAll();
        transactionRepository.deleteAll();
        transferRequestRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        userRepository.deleteAll();

        Role role = roleRepository.findByName(RoleName.ROLE_CUSTOMER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_CUSTOMER)));

        User alice = new User();
        alice.setUsername("conc_alice");
        alice.setEmail("conc_alice@test.com");
        alice.setPasswordHash("pass");
        alice.setRoles(Set.of(role));
        alice = userRepository.save(alice);

        Customer aliceCust = new Customer();
        aliceCust.setUser(alice);
        aliceCust.setFirstName("Alice");
        aliceCust.setLastName("Test");
        aliceCust.setPhone("1112223331");
        aliceCust = customerRepository.save(aliceCust);

        Account aliceAcc = new Account();
        aliceAcc.setAccountNumber("FT9000000001");
        aliceAcc.setCustomer(aliceCust);
        aliceAcc.setAccountType(AccountType.SAVINGS);
        aliceAcc.setBalance(new BigDecimal("1000.00"));
        aliceAcc.setStatus(AccountStatus.ACTIVE);
        accountRepository.save(aliceAcc);

        User bob = new User();
        bob.setUsername("conc_bob");
        bob.setEmail("conc_bob@test.com");
        bob.setPasswordHash("pass");
        bob.setRoles(Set.of(role));
        bob = userRepository.save(bob);

        Customer bobCust = new Customer();
        bobCust.setUser(bob);
        bobCust.setFirstName("Bob");
        bobCust.setLastName("Test");
        bobCust.setPhone("1112223332");
        bobCust = customerRepository.save(bobCust);

        Account bobAcc = new Account();
        bobAcc.setAccountNumber("FT9000000002");
        bobAcc.setCustomer(bobCust);
        bobAcc.setAccountType(AccountType.SAVINGS);
        bobAcc.setBalance(new BigDecimal("1000.00"));
        bobAcc.setStatus(AccountStatus.ACTIVE);
        accountRepository.save(bobAcc);

        alicePrincipal = new UserPrincipal(alice);
        bobPrincipal = new UserPrincipal(bob);
        aliceAccNum = aliceAcc.getAccountNumber();
        bobAccNum = bobAcc.getAccountNumber();
    }

    @Test
    void concurrentOpposingTransfers_PreserveTotalBalanceAndNeverDeadlock() throws Exception {
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<TransferResponse>> futures = new ArrayList<>();

        // 5 transfers of $100 Alice -> Bob, and 5 transfers of $50 Bob -> Alice simultaneously
        for (int i = 0; i < threads; i++) {
            final boolean aliceToBob = (i % 2 == 0);
            futures.add(pool.submit(() -> {
                startGate.await();
                if (aliceToBob) {
                    return transferService.initiateTransfer(
                            new TransferRequestDto(aliceAccNum, bobAccNum, new BigDecimal("100.00"), "Concurrent A->B"),
                            UUID.randomUUID().toString(),
                            alicePrincipal);
                } else {
                    return transferService.initiateTransfer(
                            new TransferRequestDto(bobAccNum, aliceAccNum, new BigDecimal("50.00"), "Concurrent B->A"),
                            UUID.randomUUID().toString(),
                            bobPrincipal);
                }
            }));
        }

        startGate.countDown();
        for (Future<TransferResponse> f : futures) {
            TransferResponse res = f.get(15, TimeUnit.SECONDS);
            assertEquals(TransferStatus.COMPLETED, res.status());
        }
        pool.shutdown();

        Account aliceFinal = accountRepository.findByAccountNumber(aliceAccNum).orElseThrow();
        Account bobFinal = accountRepository.findByAccountNumber(bobAccNum).orElseThrow();

        // Alice: 1000 - 5*100 + 5*50 = 750.00
        // Bob:   1000 + 5*100 - 5*50 = 1250.00
        assertEquals(0, new BigDecimal("750.00").compareTo(aliceFinal.getBalance()));
        assertEquals(0, new BigDecimal("1250.00").compareTo(bobFinal.getBalance()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(aliceFinal.getBalance().add(bobFinal.getBalance())));
    }

    @Test
    void concurrentSameIdempotencyKey_ExecutesExactlyOnce() throws Exception {
        String sharedKey = "idem-race-" + UUID.randomUUID();
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<String>> outcomes = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            outcomes.add(pool.submit(() -> {
                startGate.await();
                try {
                    TransferResponse r = transferService.initiateTransfer(
                            new TransferRequestDto(aliceAccNum, bobAccNum, new BigDecimal("300.00"), "Double click"),
                            sharedKey,
                            alicePrincipal);
                    return r.idempotentReplay() ? "REPLAY" : "EXECUTED";
                } catch (Exception ex) {
                    return "REJECTED_DUPLICATE";
                }
            }));
        }

        startGate.countDown();
        long executedCount = 0;
        for (Future<String> f : outcomes) {
            if ("EXECUTED".equals(f.get(15, TimeUnit.SECONDS))) {
                executedCount++;
            }
        }
        pool.shutdown();

        assertEquals(1, executedCount);
        Account aliceFinal = accountRepository.findByAccountNumber(aliceAccNum).orElseThrow();
        Account bobFinal = accountRepository.findByAccountNumber(bobAccNum).orElseThrow();
        assertEquals(0, new BigDecimal("700.00").compareTo(aliceFinal.getBalance()));
        assertEquals(0, new BigDecimal("1300.00").compareTo(bobFinal.getBalance()));
    }
}
