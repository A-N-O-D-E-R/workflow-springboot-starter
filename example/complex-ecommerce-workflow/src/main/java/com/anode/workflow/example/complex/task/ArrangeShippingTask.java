package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

@Slf4j
@Task("arrangeShippingTask")
public class ArrangeShippingTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing ArrangeShippingTask");
        String method = flag(ctx, INTERNATIONAL) ? "International Courier" : "Domestic Express";
        String trackingNumber = "TRACK-" + ctx.getCaseId();
        Variables.set(ctx, TRACKING_NUMBER, trackingNumber);
        log.info("Arranging {} shipping to: {} (tracking {})", method, string(ctx, SHIPPING_ADDRESS), trackingNumber);
        return StepResponses.proceed();
    }
}
