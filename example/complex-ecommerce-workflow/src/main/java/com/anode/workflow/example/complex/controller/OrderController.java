package com.anode.workflow.example.complex.controller;

import com.anode.workflow.example.complex.model.OrderRequest;
import com.anode.workflow.example.complex.service.ComplexOrderWorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST controller for complex order processing.
 */
@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final ComplexOrderWorkflowService workflowService;

    @PostMapping
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody OrderRequest order) {
        log.info("Received order creation request for customer: {}", order.getCustomerId());
        if (order.getOrderId() == null || order.getOrderId().isEmpty()) {
            order.setOrderId(newOrderId());
        }
        return ResponseEntity.ok(workflowService.processComplexOrder(order));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrder(@PathVariable String orderId) {
        return workflowService.describe(orderId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** Resumes an order waiting in the {@code backorder} work basket. */
    @PostMapping("/{orderId}/restock")
    public ResponseEntity<Map<String, Object>> restock(@PathVariable String orderId) {
        return ResponseEntity.ok(workflowService.restock(orderId));
    }

    /** VIP order: {@code discounted} branch, 20% off. */
    @PostMapping("/sample/vip")
    public ResponseEntity<Map<String, Object>> createSampleVIPOrder() {
        return ResponseEntity.ok(workflowService.processComplexOrder(createSampleOrder(OrderRequest.CustomerType.VIP)));
    }

    /** Corporate order: {@code discounted} branch, 15% off. */
    @PostMapping("/sample/corporate")
    public ResponseEntity<Map<String, Object>> createSampleCorporateOrder() {
        return ResponseEntity.ok(workflowService.processComplexOrder(createSampleOrder(OrderRequest.CustomerType.CORPORATE)));
    }

    /** Regular international order: {@code standard} branch, international shipping. */
    @PostMapping("/sample/international")
    public ResponseEntity<Map<String, Object>> createSampleInternationalOrder() {
        OrderRequest order = createSampleOrder(OrderRequest.CustomerType.REGULAR);
        order.setInternational(true);
        order.setShippingAddress("123 International St, London, UK");
        return ResponseEntity.ok(workflowService.processComplexOrder(order));
    }

    /** An item is out of stock: the case pends in {@code backorder} until {@code POST /{orderId}/restock}. */
    @PostMapping("/sample/backorder")
    public ResponseEntity<Map<String, Object>> createSampleBackorder() {
        OrderRequest order = createSampleOrder(OrderRequest.CustomerType.REGULAR);
        order.getItems().get(0).setInStock(false);
        return ResponseEntity.ok(workflowService.processComplexOrder(order));
    }

    /** Unsupported payment method: the case fails in the error work basket. */
    @PostMapping("/sample/declined")
    public ResponseEntity<Map<String, Object>> createSampleDeclinedOrder() {
        OrderRequest order = createSampleOrder(OrderRequest.CustomerType.REGULAR);
        order.setPaymentMethod(OrderRequest.PaymentMethod.CRYPTOCURRENCY);
        return ResponseEntity.ok(workflowService.processComplexOrder(order));
    }

    private static String newOrderId() {
        return "ORD-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private OrderRequest createSampleOrder(OrderRequest.CustomerType customerType) {
        OrderRequest order = new OrderRequest();
        order.setOrderId(newOrderId());
        order.setCustomerId("CUST-" + UUID.randomUUID().toString().substring(0, 8));
        order.setCustomerEmail("customer@example.com");
        order.setCustomerType(customerType);
        order.setItems(new java.util.ArrayList<>(List.of(
            OrderRequest.OrderItem.of("PROD-001", "Laptop", 1, new BigDecimal("1200.00"), true, "Warehouse-A"),
            OrderRequest.OrderItem.of("PROD-002", "Mouse", 2, new BigDecimal("25.00"), true, "Warehouse-B"),
            OrderRequest.OrderItem.of("PROD-003", "Keyboard", 1, new BigDecimal("75.00"), true, "Warehouse-A")
        )));
        order.setTotalAmount(new BigDecimal("1325.00"));
        order.setShippingAddress("123 Main St, City, Country");
        order.setBillingAddress("123 Main St, City, Country");
        order.setPaymentMethod(OrderRequest.PaymentMethod.CREDIT_CARD);
        order.setRequiresGiftWrap(false);
        order.setInternational(false);
        return order;
    }
}
