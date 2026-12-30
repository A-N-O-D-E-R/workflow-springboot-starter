package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/** Shipping: 50.00 international, 10.00 domestic, +5.00 gift wrap. */
@Slf4j
@Task("calculateShippingTask")
public class CalculateShippingTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing CalculateShippingTask");
        long shipping = flag(ctx, INTERNATIONAL) ? 5000 : 1000;
        if (flag(ctx, GIFT_WRAP)) {
            shipping += 500;
            log.info("Gift wrap fee added");
        }
        Variables.set(ctx, SHIPPING_CENTS, shipping);
        log.info("Total shipping cost: {}", money(shipping));
        return StepResponses.proceed();
    }
}
