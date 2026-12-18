package com.expensemanagement.service;

import com.expensemanagement.dao.ReceiptDao;
import com.expensemanagement.model.Expense;
import com.expensemanagement.model.ExpenseStatus;
import com.expensemanagement.model.Receipt;
import com.expensemanagement.model.Role;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class ReceiptService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );

    private final ReceiptDao receiptDao;
    private final ExpenseService expenseService;
    private final Path storageDir;

    public ReceiptService(ReceiptDao receiptDao, ExpenseService expenseService, String storageDirectory) {
        this.receiptDao = receiptDao;
        this.expenseService = expenseService;
        this.storageDir = Paths.get(storageDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.storageDir);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize receipt storage directory", e);
        }
    }

    public Receipt uploadReceipt(Long expenseId, Long uploaderId, String originalFilename,
                                 String contentType, byte[] data) {
        Expense expense = expenseService.getExpenseAuthorized(expenseId, uploaderId, Role.EMPLOYEE);
        if (!expense.getEmployeeId().equals(uploaderId)) {
            throw new SecurityException("Access denied: you can only upload receipts for your own expenses");
        }
        if (expense.getStatus() != ExpenseStatus.PENDING) {
            throw new IllegalStateException("Receipts can only be uploaded for PENDING expenses");
        }
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Receipt file is empty");
        }
        if (data.length > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Receipt file exceeds maximum allowed size of 5 MB");
        }
        if (contentType == null || !ALLOWED_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException("Only application/pdf, image/jpeg, and image/png are allowed");
        }
        if (!matchesMagicBytes(contentType.toLowerCase(), data)) {
            throw new IllegalArgumentException("File content does not match declared Content-Type");
        }

        String extension = extensionFor(contentType.toLowerCase());
        String storageKey = UUID.randomUUID() + extension;
        Path target = storageDir.resolve(storageKey).normalize();

        if (!target.startsWith(storageDir)) {
            throw new SecurityException("Invalid receipt storage path");
        }

        try {
            Files.write(target, data);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save receipt file to disk", e);
        }

        String safeOriginalName = sanitizeFilename(originalFilename, extension);
        Receipt receipt = new Receipt();
        receipt.setExpenseId(expenseId);
        receipt.setOriginalFilename(safeOriginalName);
        receipt.setStorageKey(storageKey);
        receipt.setContentType(contentType.toLowerCase());
        receipt.setFileSizeBytes(data.length);

        try {
            return receiptDao.save(receipt);
        } catch (Exception e) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // Best-effort cleanup if DB save fails
            }
            throw e;
        }
    }

    public List<Receipt> listReceipts(Long expenseId, Long requesterId, Role requesterRole) {
        expenseService.getExpenseAuthorized(expenseId, requesterId, requesterRole);
        return receiptDao.findByExpenseId(expenseId);
    }

    public Receipt getReceiptMetadata(Long expenseId, Long receiptId, Long requesterId, Role requesterRole) {
        expenseService.getExpenseAuthorized(expenseId, requesterId, requesterRole);
        return receiptDao.findByIdAndExpenseId(receiptId, expenseId)
                .orElseThrow(() -> new IllegalArgumentException("Receipt not found"));
    }

    public byte[] readReceiptBytes(Receipt receipt) {
        Path filePath = storageDir.resolve(receipt.getStorageKey()).normalize();
        if (!filePath.startsWith(storageDir) || !Files.exists(filePath)) {
            throw new IllegalArgumentException("Receipt file not found in storage");
        }
        try {
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read receipt file", e);
        }
    }

    private boolean matchesMagicBytes(String contentType, byte[] data) {
        if ("application/pdf".equals(contentType)) {
            return data.length >= 4 && data[0] == 0x25 && data[1] == 0x50 && data[2] == 0x44 && data[3] == 0x46;
        }
        if ("image/jpeg".equals(contentType)) {
            return data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF;
        }
        if ("image/png".equals(contentType)) {
            return data.length >= 4 && (data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47;
        }
        return false;
    }

    private String extensionFor(String contentType) {
        if ("application/pdf".equals(contentType)) {
            return ".pdf";
        }
        if ("image/jpeg".equals(contentType)) {
            return ".jpg";
        }
        return ".png";
    }

    private String sanitizeFilename(String original, String fallbackExt) {
        if (original == null || original.isBlank()) {
            return "receipt" + fallbackExt;
        }
        String clean = Paths.get(original).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        return clean.isBlank() ? "receipt" + fallbackExt : clean;
    }

}