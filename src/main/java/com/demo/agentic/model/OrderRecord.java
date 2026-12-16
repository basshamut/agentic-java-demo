package com.demo.agentic.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OrderRecord(
        String orderId,
        String customerId,
        String customerTier,
        String productName,
        BigDecimal totalAmount,
        String status,
        LocalDate orderDate,
        String carrierTrackingId
) {
}
