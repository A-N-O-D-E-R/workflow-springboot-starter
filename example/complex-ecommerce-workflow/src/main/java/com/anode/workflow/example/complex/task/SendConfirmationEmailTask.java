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
@Task("sendConfirmationEmailTask")
public class SendConfirmationEmailTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing SendConfirmationEmailTask");
        log.info("Sending confirmation to {}: order {}, charged {}, tracking {}",
                string(ctx, CUSTOMER_EMAIL), ctx.getCaseId(), money(cents(ctx, CHARGED_CENTS)),
                string(ctx, TRACKING_NUMBER));
        Variables.set(ctx, CONFIRMATION_SENT, true);
        return StepResponses.proceed();
    }
}
