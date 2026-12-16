package com.demo.agentic.repository;

import com.demo.agentic.model.OrderRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Repositorio en memoria con datos realistas de Operaciones y Soporte para que todas las demos
 * funcionen sin infraestructura externa.
 */
@Component
public class SupportDomainStore {

    public record SupportTicket(String ticketId, String orderId, String customerId, String summary, String priority, Instant createdAt) {}
    public record RefundRecord(String refundId, String orderId, BigDecimal amount, String reason, String approvedBy, Instant processedAt) {}

    private final Map<String, OrderRecord> orders = new ConcurrentHashMap<>();
    private final Map<String, String> policies = new ConcurrentHashMap<>();
    private final Map<String, SupportTicket> tickets = new ConcurrentHashMap<>();
    private final Map<String, RefundRecord> refunds = new ConcurrentHashMap<>();

    public SupportDomainStore() {
        seed();
    }

    private void seed() {
        orders.put("ORD-1001", new OrderRecord(
                "ORD-1001", "CUST-01", "VIP", "Monitor Ultrawide 34\"",
                new BigDecimal("420.00"), "DELAYED", LocalDate.now().minusDays(9), "TRK-9001"));
        orders.put("ORD-1002", new OrderRecord(
                "ORD-1002", "CUST-02", "STANDARD", "Teclado Mecánico Compacto",
                new BigDecimal("35.00"), "DAMAGED", LocalDate.now().minusDays(4), "TRK-9002"));
        orders.put("ORD-1003", new OrderRecord(
                "ORD-1003", "CUST-03", "STANDARD", "Auriculares Noise Cancelling",
                new BigDecimal("180.00"), "DELIVERED", LocalDate.now().minusDays(12), "TRK-9003"));
        orders.put("ORD-1004", new OrderRecord(
                "ORD-1004", "CUST-01", "VIP", "Docking Station Thunderbolt",
                new BigDecimal("210.00"), "IN_TRANSIT", LocalDate.now().minusDays(2), "TRK-9004"));

        policies.put("refund", "Política de reembolsos: hasta 30 días desde la entrega. Reembolsos <= 50 EUR pueden "
                + "aprobarse automáticamente para agentes autorizados; importes > 50 EUR requieren aprobación humana (HITL). "
                + "Clientes VIP con pedidos retrasados > 7 días tienen derecho a reembolso total o envío express gratuito.");
        policies.put("damaged", "Política de producto dañado: si el producto llega dañado, se abre ticket prioritario "
                + "y se ofrece reemplazo inmediato o reembolso íntegro sin coste de devolución.");
        policies.put("shipping", "Política de envíos: plazo estándar 3-5 días laborables. Si el transportista reporta "
                + "retraso superior a 7 días, el cliente puede solicitar compensación o cancelación con reembolso.");
    }

    public Optional<OrderRecord> findOrder(String orderId) {
        if (orderId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(orders.get(orderId.trim().toUpperCase()));
    }

    public String searchPolicy(String query) {
        String lower = query == null ? "" : query.toLowerCase();
        if (lower.contains("dañ") || lower.contains("damag") || lower.contains("roto")) {
            return policies.get("damaged");
        }
        if (lower.contains("env") || lower.contains("retras") || lower.contains("delay") || lower.contains("ship")) {
            return policies.get("shipping") + " " + policies.get("refund");
        }
        return policies.get("refund");
    }

    public SupportTicket createTicket(String orderId, String customerId, String summary, String priority) {
        String id = "TCK-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        SupportTicket ticket = new SupportTicket(id, orderId, customerId, summary, priority, Instant.now());
        tickets.put(id, ticket);
        return ticket;
    }

    public RefundRecord recordRefund(String orderId, BigDecimal amount, String reason, String approvedBy) {
        String id = "REF-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        RefundRecord refund = new RefundRecord(id, orderId, amount, reason, approvedBy, Instant.now());
        refunds.put(id, refund);
        return refund;
    }

    public List<SupportTicket> listTickets() {
        return List.copyOf(tickets.values());
    }

    public List<RefundRecord> listRefunds() {
        return List.copyOf(refunds.values());
    }
}
