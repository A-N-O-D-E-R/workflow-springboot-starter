package com.anode.workflow.example.complex.service;

import com.anode.workflow.entities.steps.Step.StepType;
import com.anode.workflow.entities.workflows.WorkflowDefinition;
import com.anode.workflow.entities.workflows.WorkflowVariables;
import com.anode.workflow.example.complex.model.OrderRequest;
import com.anode.workflow.example.complex.route.CustomerTypeRoute;
import com.anode.workflow.spring.autoconfigure.model.WorkflowNode;
import com.anode.workflow.spring.autoconfigure.runtime.CaseInfo;
import com.anode.workflow.spring.autoconfigure.runtime.WorkflowEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/**
 * Orchestrates the e-commerce workflow:
 *
 * <pre>
 * validateOrder -> customerTypeRoute --discounted--> applyDiscount --+
 *                                    \--standard-------------------+--> checkInventory
 *   -> reserveInventory -> calculateShipping -> processPayment -> updateInventory
 *   -> notifyWarehouse -> arrangeShipping -> sendConfirmation
 * </pre>
 *
 * <p>{@code checkInventory} pends the case in the {@code backorder} work basket when an item is out
 * of stock ({@link #restock} resumes it); {@code processPayment} fails it for unsupported payment
 * methods.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComplexOrderWorkflowService {

    private final WorkflowEngine workflowEngine;

    /** The workflow definition, built from task/route bean names. */
    public WorkflowDefinition definition() {
        List<WorkflowNode> nodes = new ArrayList<>();
        nodes.add(task("validateOrder", "validateOrderTask", "customerType"));
        nodes.add(route("customerType", "customerTypeRoute", Map.of(
                CustomerTypeRoute.DISCOUNTED, "applyDiscount",
                CustomerTypeRoute.STANDARD, "checkInventory")));
        nodes.add(task("applyDiscount", "applyDiscountTask", "checkInventory"));
        nodes.add(task("checkInventory", "checkInventoryTask", "reserveInventory"));
        nodes.add(task("reserveInventory", "reserveInventoryTask", "calculateShipping"));
        nodes.add(task("calculateShipping", "calculateShippingTask", "processPayment"));
        nodes.add(task("processPayment", "processPaymentTask", "updateInventory"));
        nodes.add(task("updateInventory", "updateInventoryTask", "notifyWarehouse"));
        nodes.add(task("notifyWarehouse", "notifyWarehouseTask", "arrangeShipping"));
        nodes.add(task("arrangeShipping", "arrangeShippingTask", "sendConfirmation"));
        nodes.add(task("sendConfirmation", "sendConfirmationEmailTask", "end"));
        return workflowEngine.buildDefinitionFromNodes(nodes);
    }

    /** Runs a new order until it completes, pends (backorder) or fails; returns its state. */
    public Map<String, Object> processComplexOrder(OrderRequest order) {
        log.info("================================================");
        log.info("Starting complex workflow for order: {} (customer {} / {})",
                order.getOrderId(), order.getCustomerId(), order.getCustomerType());
        workflowEngine.startWorkflow(order.getOrderId(), definition(), toVariables(order));
        Map<String, Object> state = describe(order.getOrderId()).orElseThrow();
        log.info("Order {} -> {}", order.getOrderId(), state.get("caseStatus"));
        log.info("================================================");
        return state;
    }

    /** Resumes an order waiting in the {@code backorder} work basket: items are now in stock. */
    public Map<String, Object> restock(String orderId) {
        workflowEngine.resumeWorkflow(orderId, Map.of(RESTOCKED, true));
        return describe(orderId).orElseThrow();
    }

    /** The persisted state of an order's case. */
    public Optional<Map<String, Object>> describe(String orderId) {
        return workflowEngine.caseInfo(orderId).map(ComplexOrderWorkflowService::toMap);
    }

    private static Map<String, Object> toMap(CaseInfo info) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderId", info.caseId());
        body.put("caseStatus", info.status());
        body.put("workBasket", info.workBasket());
        body.put("pendingStep", info.step());
        body.put("error", info.error());
        WorkflowVariables vars = info.variables();
        for (String name : List.of(CUSTOMER_TYPE, TOTAL_CENTS, DISCOUNT_CENTS, FINAL_AMOUNT_CENTS, SHIPPING_CENTS,
                CHARGED_CENTS, TRANSACTION_ID, TRACKING_NUMBER, CONFIRMATION_SENT)) {
            Object value = vars.getObject(name);
            if (value != null) {
                body.put(name, value);
            }
        }
        return body;
    }

    private static Map<String, Object> toVariables(OrderRequest order) {
        long total = cents(order.getTotalAmount());
        Map<String, Object> vars = new HashMap<>();
        vars.put(CUSTOMER_ID, String.valueOf(order.getCustomerId()));
        vars.put(CUSTOMER_EMAIL, String.valueOf(order.getCustomerEmail()));
        vars.put(CUSTOMER_TYPE, order.getCustomerType() == null ? "NEW" : order.getCustomerType().name());
        vars.put(TOTAL_CENTS, total);
        vars.put(FINAL_AMOUNT_CENTS, total); // lowered by applyDiscountTask on the discounted branch
        vars.put(SHIPPING_ADDRESS, String.valueOf(order.getShippingAddress()));
        vars.put(PAYMENT_METHOD, order.getPaymentMethod() == null ? "CREDIT_CARD" : order.getPaymentMethod().name());
        vars.put(GIFT_WRAP, order.isRequiresGiftWrap());
        vars.put(INTERNATIONAL, order.isInternational());
        if (order.getPromoCode() != null) {
            vars.put(PROMO_CODE, order.getPromoCode());
        }
        List<Map<String, Object>> items = new ArrayList<>();
        if (order.getItems() != null) {
            for (OrderRequest.OrderItem item : order.getItems()) {
                Map<String, Object> m = new HashMap<>();
                m.put("productId", item.getProductId());
                m.put("productName", item.getProductName());
                m.put("quantity", item.getQuantity());
                m.put("unitPriceCents", cents(item.getUnitPrice()));
                m.put("inStock", item.isInStock());
                m.put("warehouse", item.getWarehouseLocation());
                items.add(m);
            }
        }
        vars.put(ITEMS, items);
        return vars;
    }

    private static long cents(BigDecimal amount) {
        return amount == null ? 0L : amount.movePointRight(2).longValue();
    }

    private static WorkflowNode task(String name, String bean, String next) {
        WorkflowNode node = new WorkflowNode(name);
        node.setComponent(bean);
        node.setNext(next);
        return node;
    }

    private static WorkflowNode route(String name, String bean, Map<String, String> branches) {
        WorkflowNode node = new WorkflowNode(name);
        node.setComponent(bean);
        node.setType(StepType.S_ROUTE);
        List<WorkflowNode.Branch> list = new ArrayList<>();
        branches.forEach((branchName, next) -> {
            WorkflowNode.Branch b = new WorkflowNode.Branch();
            b.name = branchName;
            b.next = next;
            list.add(b);
        });
        node.setBranches(list);
        return node;
    }
}
