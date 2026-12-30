package com.anode.workflow.spring.autoconfigure.runtime;

import com.anode.workflow.entities.workflows.WorkflowVariables;

/**
 * The persisted state of a case.
 *
 * @param caseId the case
 * @param status where it stands
 * @param workBasket the work basket it pends in, when {@link CaseStatus#PENDING} or {@link CaseStatus#FAILED}
 * @param step the step it pends at, when pended
 * @param error the error of the failed step, when {@link CaseStatus#FAILED} and the step gave one
 * @param variables its process variables
 */
public record CaseInfo(
        String caseId, CaseStatus status, String workBasket, String step, String error, WorkflowVariables variables) {}
