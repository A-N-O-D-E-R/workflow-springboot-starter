package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/**
 * Checks stock. When an item is out of stock the case pends in the {@code backorder} work basket;
 * resuming it (after a restock, variable {@code restocked=true}) runs this check again.
 */
@Slf4j
@Task("checkInventoryTask")
public class CheckInventoryTask implements ContextualTask {

    public static final String BACKORDER = "backorder";

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing CheckInventoryTask");
        boolean allInStock = flag(ctx, RESTOCKED)
                || items(ctx).stream().allMatch(item -> Boolean.TRUE.equals(item.get("inStock")));
        if (!allInStock) {
            log.warn("Some items out of stock: order {} waits in work basket '{}'", ctx.getCaseId(), BACKORDER);
            return StepResponses.pendAndRetry(BACKORDER);
        }
        log.info("All items in stock");
        return StepResponses.proceed();
    }
}
