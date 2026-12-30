package com.anode.workflow.example.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Processes the payment of a validated order. */
@Task("processPaymentTask")
public class ProcessPaymentTask implements ContextualTask {

    private static final Logger logger = LoggerFactory.getLogger(ProcessPaymentTask.class);

    @Override
    public TaskResponse execute(WorkflowContext context) {
        logger.info("Processing payment for order: {}", context.getCaseId());

        if (!"VALIDATED".equals(Variables.get(context, "status"))) {
            logger.error("Cannot process payment for order {} - not validated", context.getCaseId());
            return StepResponses.error("Order is not validated");
        }
        Long amountCents = (Long) Variables.get(context, "amountCents");
        Variables.set(context, "status", "PAYMENT_PROCESSED");
        logger.info("Payment processed for order {}, amount: ${}", context.getCaseId(), amountCents / 100.0);
        return StepResponses.proceed();
    }
}
