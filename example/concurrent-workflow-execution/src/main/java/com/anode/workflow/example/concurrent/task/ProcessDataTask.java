package com.anode.workflow.example.concurrent.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

import static com.anode.workflow.example.concurrent.task.RequestVariables.*;

/** Simulates heavy processing: the time per item depends on the processing type. */
@Slf4j
@Task("processDataTask")
public class ProcessDataTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        List<String> items = dataItems(ctx);
        String type = string(ctx, TYPE);
        log.info("[{}] Processing {} data items...", ctx.getCaseId(), items.size());

        long start = System.currentTimeMillis();
        for (String ignored : items) {
            sleep(millisPerItem(type));
        }
        Variables.set(ctx, PROCESSED_COUNT, items.size());
        log.info("[{}] Processed {} items in {}ms", ctx.getCaseId(), items.size(), System.currentTimeMillis() - start);
        return StepResponses.proceed();
    }

    private static long millisPerItem(String type) {
        return switch (String.valueOf(type)) {
            case "IMAGE_PROCESSING" -> 200;
            case "VIDEO_PROCESSING" -> 500;
            case "DOCUMENT_PROCESSING" -> 150;
            case "DATA_ANALYSIS" -> 300;
            case "REPORT_GENERATION" -> 400;
            default -> 100;
        };
    }
}
