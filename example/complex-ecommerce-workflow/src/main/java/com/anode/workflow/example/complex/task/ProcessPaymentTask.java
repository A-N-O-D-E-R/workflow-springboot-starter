package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/** Charges final amount + shipping. Cryptocurrency is declined: the case fails (error work basket). */
@Slf4j
@Task("processPaymentTask")
public class ProcessPaymentTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing ProcessPaymentTask");
        String method = string(ctx, PAYMENT_METHOD);
        long amount = cents(ctx, FINAL_AMOUNT_CENTS) + cents(ctx, SHIPPING_CENTS);
        log.info("Charging {} by {} for order {}", money(amount), method, ctx.getCaseId());

        if ("CRYPTOCURRENCY".equals(method)) {
            log.error("Payment declined for order {}", ctx.getCaseId());
            return StepResponses.error("Payment method not supported: " + method);
        }
        String transactionId = "TXN-" + ctx.getCaseId();
        Variables.set(ctx, CHARGED_CENTS, amount);
        Variables.set(ctx, TRANSACTION_ID, transactionId);
        log.info("Payment processed with transaction ID: {}", transactionId);
        return StepResponses.proceed();
    }
}
