package com.anode.workflow.example.service;

import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.example.model.Order;
import com.anode.workflow.spring.autoconfigure.runtime.CaseStatus;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import com.anode.workflow.spring.autoconfigure.runtime.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs orders through the two-step workflow {@code validateOrderTask -> processPaymentTask}.
 *
 * <p>The order is passed as simple process variables (customer, amount in cents); the tasks write
 * the resulting {@code status} back into the case.
 */
@Service
@RequiredArgsConstructor
public class OrderWorkflowService {

    private static final Logger logger = LoggerFactory.getLogger(OrderWorkflowService.class);

    public static final String ENGINE = "order-engine";
    static final List<String> STEPS = List.of("validateOrderTask", "processPaymentTask");

    private final WorkflowEngine workflowEngine;

    public Order processOrder(Order order) {
        if (order.getOrderId() == null) {
            order.setOrderId(UUID.randomUUID().toString());
        }
        logger.info("Starting workflow for order: {}", order.getOrderId());

        long amountCents = order.getAmount() == null ? 0L : Math.round(order.getAmount() * 100);
        WorkflowContext ctx = workflowEngine.startWorkflow(
                order.getOrderId(),
                ENGINE,
                STEPS,
                Map.of(
                        "customerName", order.getCustomerName() == null ? "" : order.getCustomerName(),
                        "amountCents", amountCents));

        CaseStatus caseStatus = workflowEngine.statusOf(ctx);
        order.setStatus((String) Variables.get(ctx, "status"));
        logger.info("Workflow for order {} ended {} with status {}", order.getOrderId(), caseStatus, order.getStatus());
        return order;
    }
}
