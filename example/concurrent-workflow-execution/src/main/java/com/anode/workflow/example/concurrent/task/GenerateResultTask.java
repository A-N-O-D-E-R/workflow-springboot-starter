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
@Task("generateResultTask")
public class GenerateResultTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("[{}] Generating result", ctx.getCaseId());
        sleep(100); // simulate result generation
        String resultId = "RESULT-" + ctx.getCaseId();
        Variables.set(ctx, RESULT_ID, resultId);
        log.info("[{}] Result generated: {}", ctx.getCaseId(), resultId);
        return StepResponses.proceed();
    }
}
