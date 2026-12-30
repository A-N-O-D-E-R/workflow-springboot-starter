package com.anode.workflow.example.concurrent.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.concurrent.task.RequestVariables.*;

@Slf4j
@Task("notifyUserTask")
public class NotifyUserTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("[{}] Notifying user {} of {}", ctx.getCaseId(), string(ctx, USER_ID), string(ctx, RESULT_ID));
        Variables.set(ctx, USER_NOTIFIED, true);
        return StepResponses.proceed();
    }
}
