package com.anode.workflow.example.complex.task;

import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/** Applies the discount of the {@code discounted} branch: VIP 20%, corporate 15%, promo code 10%. */
@Slf4j
@Task("applyDiscountTask")
public class ApplyDiscountTask implements ContextualTask {

    @Override
    public TaskResponse execute(WorkflowContext ctx) {
        log.info("==> Executing ApplyDiscountTask");
        long total = cents(ctx, TOTAL_CENTS);
        int percent = switch (String.valueOf(string(ctx, CUSTOMER_TYPE))) {
            case "VIP" -> 20;
            case "CORPORATE" -> 15;
            default -> 10; // promo code
        };
        long discount = total * percent / 100;
        Variables.set(ctx, DISCOUNT_CENTS, discount);
        Variables.set(ctx, FINAL_AMOUNT_CENTS, total - discount);
        log.info("{}% discount: {}, final amount: {}", percent, money(discount), money(total - discount));
        return StepResponses.proceed();
    }
}
