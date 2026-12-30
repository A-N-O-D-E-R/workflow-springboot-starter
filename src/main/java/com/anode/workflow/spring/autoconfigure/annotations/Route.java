package com.anode.workflow.spring.autoconfigure.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.core.annotation.AliasFor;
import org.springframework.stereotype.Component;

/**
 * Marks a class as a workflow route: the component of an {@code s_route}/{@code p_route} step,
 * looked up by its bean name. The class must implement {@code InvokableRoute} or {@code
 * ContextualRoute}; this is checked at startup.
 *
 * <pre>
 * {@literal @}Route("amountRoute")
 * public class AmountRoute implements ContextualRoute {
 *     public RouteResponse execute(WorkflowContext context) {
 *         return StepResponses.branch(amount(context) &gt; 1000 ? "manual" : "auto");
 *     }
 * }
 * </pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Component
public @interface Route {

    /** Bean name, used as the route's component name in definitions; derived from the class when empty. */
    @AliasFor(annotation = Component.class, attribute = "value")
    String value() default "";
}
