package com.anode.workflow.example.complex.route;

import com.anode.workflow.entities.steps.responses.RouteResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Route;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualRoute;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import lombok.extern.slf4j.Slf4j;

import static com.anode.workflow.example.complex.task.OrderVariables.*;

/**
 * Conditional routing on the customer type: VIP and corporate customers, or any order with a promo
 * code, take the {@code discounted} branch (through {@code applyDiscountTask}); the others go
 * straight to the inventory check ({@code standard} branch).
 */
@Slf4j
@Route("customerTypeRoute")
public class CustomerTypeRoute implements ContextualRoute {

    public static final String DISCOUNTED = "discounted";
    public static final String STANDARD = "standard";

    @Override
    public RouteResponse execute(WorkflowContext ctx) {
        String type = string(ctx, CUSTOMER_TYPE);
        String promo = string(ctx, PROMO_CODE);
        boolean discounted = "VIP".equals(type) || "CORPORATE".equals(type) || (promo != null && !promo.isBlank());
        String branch = discounted ? DISCOUNTED : STANDARD;
        log.info("==> CustomerTypeRoute: customer type {} -> branch '{}'", type, branch);
        return StepResponses.branch(branch);
    }
}
