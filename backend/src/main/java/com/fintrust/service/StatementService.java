package com.fintrust.service;

import com.fintrust.dto.StatementResponse;
import com.fintrust.dto.TransactionResponse;
import com.fintrust.entity.Account;
import com.fintrust.exception.InvalidOperationException;
import com.fintrust.exception.ResourceNotFoundException;
import com.fintrust.repository.AccountRepository;
import com.fintrust.repository.TransactionRepository;
import com.fintrust.security.UserPrincipal;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class StatementService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneOffset.UTC);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final AccountService accountService;
    private final TransactionService transactionService;

    public StatementService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            AccountService accountService,
            TransactionService transactionService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    @Transactional(readOnly = true)
    public StatementResponse getStatement(
            String accountNumber, LocalDate startDate, LocalDate endDate, UserPrincipal principal) {
        if (startDate.isAfter(endDate)) {
            throw new InvalidOperationException("Start date cannot be after end date");
        }

        Account account = accountRepository.findByAccountNumberWithOwner(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
        accountService.verifyOwnershipOrStaff(account, principal);

        Instant startInstant = startDate.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant endInstant = endDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusNanos(1);

        List<TransactionResponse> txs = transactionRepository
                .findStatementTransactions(account.getId(), startInstant, endInstant)
                .stream()
                .map(transactionService::toResponse)
                .toList();

        String holder = account.getCustomer().getFirstName() + " " + account.getCustomer().getLastName();
        return new StatementResponse(
                account.getAccountNumber(),
                holder,
                account.getAccountType().name(),
                account.getBalance(),
                startDate,
                endDate,
                txs
        );
    }

    @Transactional(readOnly = true)
    public byte[] generateStatementPdf(
            String accountNumber, LocalDate startDate, LocalDate endDate, UserPrincipal principal) {
        StatementResponse statement = getStatement(accountNumber, startDate, endDate, principal);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 40, 40);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(15, 23, 42));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(71, 85, 105));
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(30, 41, 59));

            Paragraph title = new Paragraph("FinTrust Bank - Official Account Statement", titleFont);
            title.setSpacingAfter(6);
            doc.add(title);

            Paragraph meta = new Paragraph(
                    "Account Holder: " + statement.accountHolderName() + "\n"
                            + "Account Number: " + statement.accountNumber() + " (" + statement.accountType() + ")\n"
                            + "Statement Period: " + statement.startDate() + " to " + statement.endDate() + "\n"
                            + "Current Balance: $" + statement.currentBalance().toPlainString(),
                    subFont);
            meta.setSpacingAfter(14);
            doc.add(meta);

            PdfPTable table = new PdfPTable(new float[]{2.2f, 2.3f, 1.8f, 1.6f, 1.8f, 2.8f});
            table.setWidthPercentage(100);

            String[] headers = {"Date (UTC)", "Reference", "Type", "Amount ($)", "Balance ($)", "Description"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(new Color(15, 118, 110));
                cell.setPadding(6);
                table.addCell(cell);
            }

            if (statement.transactions().isEmpty()) {
                PdfPCell empty = new PdfPCell(new Phrase("No transactions recorded in this date range.", cellFont));
                empty.setColspan(6);
                empty.setPadding(10);
                table.addCell(empty);
            } else {
                for (TransactionResponse tx : statement.transactions()) {
                    table.addCell(new PdfPCell(new Phrase(TS_FMT.format(tx.createdAt()), cellFont)));
                    table.addCell(new PdfPCell(new Phrase(tx.referenceNumber(), cellFont)));
                    table.addCell(new PdfPCell(new Phrase(tx.transactionType().name(), cellFont)));
                    table.addCell(new PdfPCell(new Phrase(tx.amount().toPlainString(), cellFont)));
                    table.addCell(new PdfPCell(new Phrase(tx.balanceAfter().toPlainString(), cellFont)));
                    table.addCell(new PdfPCell(new Phrase(tx.description() != null ? tx.description() : "", cellFont)));
                }
            }

            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new InvalidOperationException("Failed to generate PDF statement: " + ex.getMessage());
        }
    }
}
