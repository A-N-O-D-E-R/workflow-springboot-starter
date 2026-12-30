package com.anode.workflow.example.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Validates an order: its amount (process variable {@code amountCents}) must be positive.
 *
 * <p>A singleton bean shared by every case: all inputs come from the process variables and the
 * outcome is written back as the {@code status} variable.
 */
@Task("validateOrderTask")
public class ValidateOrderTask implements ContextualTask {

    private static final Logger logger = LoggerFactory.getLogger(ValidateOrderTask.class);

    @Override
    public TaskResponse execute(WorkflowContext context) {
        Long amountCents = (Long) Variables.get(context, "amountCents");
        logger.info("Validating order: {}", context.getCaseId());

        if (amountCents != null && amountCents > 0) {
            Variables.set(context, "status", "VALIDATED");
            logger.info("Order {} validated successfully", context.getCaseId());
            return StepResponses.proceed();
        }
        Variables.set(context, "status", "INVALID");
        logger.warn("Order {} validation failed", context.getCaseId());
        return StepResponses.error("Order amount must be positive");
    }
}
