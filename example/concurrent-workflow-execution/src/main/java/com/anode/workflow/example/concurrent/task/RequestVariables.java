package com.anode.workflow.example.concurrent.task;

import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;

import java.util.List;

/**
 * Process variables of a processing case. Tasks are singleton beans shared by all concurrent
 * cases: they read their inputs from, and write their outputs to, these variables only.
 */
public final class RequestVariables {

    public static final String USER_ID = "userId";
    public static final String TYPE = "type";
    public static final String DATA_ITEMS = "dataItems";
    public static final String PRIORITY = "priority";
    public static final String PROCESSED_COUNT = "processedCount";
    public static final String RESULT_ID = "resultId";
    public static final String USER_NOTIFIED = "userNotified";

    private RequestVariables() {}

    public static String string(WorkflowContext ctx, String name) {
        Object value = Variables.get(ctx, name);
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    public static List<String> dataItems(WorkflowContext ctx) {
        Object value = Variables.get(ctx, DATA_ITEMS);
        return value instanceof List<?> list ? (List<String>) list : List.of();
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
