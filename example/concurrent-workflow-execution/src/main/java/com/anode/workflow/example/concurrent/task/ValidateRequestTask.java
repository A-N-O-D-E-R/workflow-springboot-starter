package com.anode.workflow.example.concurrent.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.concurrent.task.RequestVariables.*;

@Slf4j
@Task("validateRequestTask")
public class ValidateRequestTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        int items = dataItems(ctx).size();
        log.info("[{}] Validating request - Type: {}, Items: {}", ctx.getCaseId(), string(ctx, TYPE), items);
        sleep(100); // simulate validation time
        if (items == 0) {
            return StepResponses.error("No data items");
        }
        return StepResponses.proceed();
    }
}
