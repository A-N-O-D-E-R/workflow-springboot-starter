package com.anode.workflow.spring.autoconfigure.runtime;

import java.util.List;
import java.util.Map;

import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.entities.workflows.WorkflowVariable.WorkflowVariableType;
import com.anode.workflow.entities.workflows.WorkflowVariables;

/** Process variables from plain Java values, with the variable type inferred. */
public final class Variables {

    private Variables() {}

    /** The most specific variable type for a value, so it persists as readable text when possible. */
    public static WorkflowVariableType typeOf(Object value) {
        return switch (value) {
            case String s -> WorkflowVariableType.STRING;
            case Boolean b -> WorkflowVariableType.BOOLEAN;
            case Integer i -> WorkflowVariableType.INTEGER;
            case Long l -> WorkflowVariableType.LONG;
            case List<?> list when !list.isEmpty() && list.stream().allMatch(String.class::isInstance) ->
                    WorkflowVariableType.LIST_OF_STRING;
            case List<?> list when !list.isEmpty() && list.stream().allMatch(Boolean.class::isInstance) ->
                    WorkflowVariableType.LIST_OF_BOOLEAN;
            case List<?> list when !list.isEmpty() && list.stream().allMatch(Integer.class::isInstance) ->
                    WorkflowVariableType.LIST_OF_INTEGER;
            case List<?> list when !list.isEmpty() && list.stream().allMatch(Long.class::isInstance) ->
                    WorkflowVariableType.LIST_OF_LONG;
            case List<?> list -> WorkflowVariableType.LIST_OF_OBJECT;
            case null, default -> WorkflowVariableType.OBJECT;
        };
    }

    /** Variables holding the entries of {@code map} (none when null). */
    public static WorkflowVariables of(Map<String, Object> map) {
        WorkflowVariables vars = new WorkflowVariables();
        if (map != null) {
            map.forEach((name, value) -> vars.setValue(name, typeOf(value), value));
        }
        return vars;
    }

    /** Sets a process variable of the case, inferring its type. */
    public static void set(WorkflowContext context, String name, Object value) {
        WorkflowVariables vars = context.getProcessVariables();
        if (vars == null) {
            throw new IllegalStateException("The workflow context has no process variables");
        }
        vars.setValue(name, typeOf(value), value);
    }

    /** A process variable of the case, or {@code null} when absent. */
    public static Object get(WorkflowContext context, String name) {
        WorkflowVariables vars = context.getProcessVariables();
        return vars == null ? null : vars.getObject(name);
    }
}
