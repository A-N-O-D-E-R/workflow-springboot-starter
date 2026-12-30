package com.anode.workflow.spring.autoconfigure.runtime;

import java.util.function.Supplier;

import com.anode.workflow.entities.steps.responses.RouteResponse;
import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;

/**
 * Runs around every task and route the engine invokes (cross-cutting concerns: step history,
 * metrics, tracing, MDC). Declare it as a bean; several interceptors run in {@code @Order} order,
 * the first one outermost.
 *
 * <p>{@code next} runs the step (and the inner interceptors). An exception thrown by the step
 * propagates through the interceptor; the engine then pends the case in the error work basket.
 */
public interface StepInterceptor {

    /** Around a task; {@code component} is the bean name of the task. */
    default TaskResponse aroundTask(WorkflowContext context, String component, Supplier<TaskResponse> next) {
        return next.get();
    }

    /** Around a route; {@code component} is the bean name of the route. */
    default RouteResponse aroundRoute(WorkflowContext context, String component, Supplier<RouteResponse> next) {
        return next.get();
    }
}
