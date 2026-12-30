package com.anode.workflow.example.controller;

import com.anode.workflow.example.model.Order;
import com.anode.workflow.example.service.OrderWorkflowService;
import com.anode.workflow.spring.autoconfigure.runtime.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REST controller for order management using workflow engine.
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderWorkflowService orderWorkflowService;
    private final WorkflowEngine workflowEngine;

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody Order order) {
        return ResponseEntity.ok(orderWorkflowService.processOrder(order));
    }

    /** The persisted state of the order's case. */
    @GetMapping("/{orderId}")
    public ResponseEntity<Map<String, Object>> getOrderStatus(@PathVariable String orderId) {
        return workflowEngine.caseInfo(orderId, OrderWorkflowService.ENGINE)
                .map(info -> {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("orderId", info.caseId());
                    body.put("caseStatus", info.status());
                    body.put("orderStatus", info.variables().getString("status"));
                    body.put("workBasket", info.workBasket());
                    body.put("pendingStep", info.step());
                    body.put("error", info.error());
                    return ResponseEntity.ok(body);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Order workflow service is healthy");
    }
}
