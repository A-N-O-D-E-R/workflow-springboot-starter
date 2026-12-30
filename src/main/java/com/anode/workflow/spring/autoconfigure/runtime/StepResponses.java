package com.anode.workflow.spring.autoconfigure.runtime;

import java.util.List;

import com.anode.workflow.WorkflowService;
import com.anode.workflow.entities.steps.responses.RouteResponse;
import com.anode.workflow.entities.steps.responses.StepResponseType;
import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.service.ErrorHandler;

/** The responses a task or route returns, without spelling out ticket and work basket arguments. */
public final class StepResponses {

    private StepResponses() {}

    /** Continue with the next step. */
    public static TaskResponse proceed() {
        return new TaskResponse(StepResponseType.OK_PROCEED, "", "");
    }

    /** Pend the case in {@code workBasket}; resuming it continues with the next step. */
    public static TaskResponse pend(String workBasket) {
        return new TaskResponse(StepResponseType.OK_PEND, "", workBasket);
    }

    /** Pend the case in {@code workBasket}; resuming it runs this step again. */
    public static TaskResponse pendAndRetry(String workBasket) {
        return new TaskResponse(StepResponseType.OK_PEND_EOR, "", workBasket);
    }

    /**
     * Fail the step: the case pends in the error work basket ({@code
     * workflow.runtime.error-workbasket}) with {@code message} as its error.
     */
    public static TaskResponse error(String message) {
        return new TaskResponse(StepResponseType.ERROR_PEND, "", errorWorkBasket(), new ErrorHandler(0, message));
    }

    /** Take the given branches. */
    public static RouteResponse branch(String... branches) {
        return new RouteResponse(StepResponseType.OK_PROCEED, List.of(branches), null);
    }

    /** Fail the route: the case pends in the error work basket with {@code message} as its error. */
    public static RouteResponse routeError(String message) {
        return new RouteResponse(StepResponseType.ERROR_PEND, null, errorWorkBasket(), new ErrorHandler(0, message));
    }

    /** The configured error work basket ({@code workflow.runtime.error-workbasket}). */
    public static String errorWorkBasket() {
        return WorkflowService.instance().getErrorWorkbasket();
    }
}
