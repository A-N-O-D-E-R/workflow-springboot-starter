package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.items;

@Slf4j
@Task("reserveInventoryTask")
public class ReserveInventoryTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing ReserveInventoryTask");
        items(ctx).forEach(item -> log.info("Reserving {} units of {} from warehouse {}",
                item.get("quantity"), item.get("productName"), item.get("warehouse")));
        log.info("Inventory reservation completed");
        return StepResponses.proceed();
    }
}
