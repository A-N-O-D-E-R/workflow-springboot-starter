package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/** Validates order data, customer information, and business rules. */
@Slf4j
@Task("validateOrderTask")
public class ValidateOrderTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing ValidateOrderTask for order {}", ctx.getCaseId());
        long total = cents(ctx, TOTAL_CENTS);
        int itemCount = items(ctx).size();
        log.info("Customer: {} (Type: {}), total: {}, items: {}",
                string(ctx, CUSTOMER_ID), string(ctx, CUSTOMER_TYPE), money(total), itemCount);

        if (total < 0) {
            log.error("Invalid order amount: {}", money(total));
            return StepResponses.error("Invalid order amount: " + money(total));
        }
        if (itemCount == 0) {
            log.error("Order has no items");
            return StepResponses.error("Order has no items");
        }
        log.info("Order validation successful");
        return StepResponses.proceed();
    }
}
