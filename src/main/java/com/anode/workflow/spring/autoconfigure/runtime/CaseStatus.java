package com.anode.workflow.spring.autoconfigure.runtime;

import com.anode.workflow.entities.workflows.WorkflowContext;

/** Where a case stands. */
public enum CaseStatus {
    /** Ran to its end. */
    COMPLETED,
    /** Pended in a work basket, waiting to be resumed. */
    PENDING,
    /** A step failed: pended in the error work basket. */
    FAILED,
    /** Cancelled with {@code WorkflowEngine.cancelWorkflow}: it never runs again. */
    CANCELLED,
    /**
     * Started, neither pended nor completed: an operation is running it now, or one was
     * interrupted (process crash). Only reported by {@code WorkflowEngine.caseInfo}.
     */
    RUNNING;

    /**
     * The status of the case {@code context} was returned for by {@code startWorkflow}/{@code
     * resumeWorkflow}: {@link #COMPLETED}, {@link #PENDING} or {@link #FAILED}.
     */
    public static CaseStatus of(WorkflowContext context) {
        String workBasket = context.getPendWorkBasket();
        if (workBasket == null || workBasket.isBlank()) {
            return COMPLETED;
        }
        return ofWorkBasket(workBasket);
    }

    static CaseStatus ofWorkBasket(String workBasket) {
        return workBasket.equals(StepResponses.errorWorkBasket()) ? FAILED : PENDING;
    }
}
