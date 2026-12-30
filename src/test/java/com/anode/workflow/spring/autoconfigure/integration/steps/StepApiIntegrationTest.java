package com.anode.workflow.spring.autoconfigure.integration.steps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anode.workflow.entities.steps.responses.RouteResponse;
import com.anode.workflow.entities.steps.responses.TaskResponse;
import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.spring.autoconfigure.annotations.Route;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.CaseInfo;
import com.anode.workflow.spring.autoconfigure.runtime.CaseStatus;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualRoute;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.runtime.StepInterceptor;
import com.anode.workflow.spring.autoconfigure.runtime.StepResponses;
import com.anode.workflow.spring.autoconfigure.runtime.Variables;
import com.anode.workflow.spring.autoconfigure.runtime.WorkflowEngine;
import com.anode.workflow.spring.autoconfigure.scanner.TaskScanner;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.support.GenericApplicationContext;

/**
 * A case run from a JSON journey on memory storage: {@code @Route}, {@link StepInterceptor},
 * {@link StepResponses}, {@link Variables} and {@link CaseStatus} together.
 */
@SpringBootTest(
        classes = StepApiIntegrationTest.App.class,
        properties = {"workflow.engines[0].name=main", "workflow.engines[0].storage.type=memory"})
class StepApiIntegrationTest {

    static final String JOURNEY = """
            {"name": "order", "flow": [
              {"name": "start", "component": "prepare", "next": "decide"},
              {"name": "decide", "type": "s_route", "component": "amountRoute", "branches": [
                {"name": "auto", "next": "finish"},
                {"name": "manual", "next": "review"}]},
              {"name": "review", "component": "review", "next": "failing"},
              {"name": "failing", "component": "failing", "next": "end"},
              {"name": "finish", "component": "finish", "next": "end"}]}
            """;

    @SpringBootApplication(excludeName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration"
    })
    static class App {
        @Bean("prepare") Prepare prepare() { return new Prepare(); }
        @Bean("amountRoute") AmountRoute amountRoute() { return new AmountRoute(); }
        @Bean("review") Review review() { return new Review(); }
        @Bean("failing") Failing failing() { return new Failing(); }
        @Bean("finish") Finish finish() { return new Finish(); }
        @Bean Recorder recorder() { return new Recorder(); }
        /** A task that depends on the engine (e.g. to start a child case): no circular dependency. */
        @Bean("usesEngine") UsesEngine usesEngine(WorkflowEngine engine) { return new UsesEngine(engine); }
    }

    @Task("usesEngine")
    record UsesEngine(WorkflowEngine engine) implements ContextualTask {
        public TaskResponse execute(WorkflowContext context) {
            return StepResponses.proceed();
        }
    }

    @Task("prepare")
    static class Prepare implements ContextualTask {
        public TaskResponse execute(WorkflowContext context) {
            Variables.set(context, "prepared", true);
            return StepResponses.proceed();
        }
    }

    @Route("amountRoute")
    static class AmountRoute implements ContextualRoute {
        public RouteResponse execute(WorkflowContext context) {
            return StepResponses.branch((Integer) Variables.get(context, "amount") > 1000 ? "manual" : "auto");
        }
    }

    /** Pends waiting for a reviewer; resuming continues with the next step. */
    @Task("review")
    static class Review implements ContextualTask {
        public TaskResponse execute(WorkflowContext context) {
            return StepResponses.pend("reviewers");
        }
    }

    @Task("failing")
    static class Failing implements ContextualTask {
        public TaskResponse execute(WorkflowContext context) {
            return StepResponses.error("boom");
        }
    }

    @Task("finish")
    static class Finish implements ContextualTask {
        public TaskResponse execute(WorkflowContext context) {
            return StepResponses.proceed();
        }
    }

    /** Records "case:component" around every step. */
    static class Recorder implements StepInterceptor {
        final List<String> seen = new CopyOnWriteArrayList<>();

        public TaskResponse aroundTask(WorkflowContext context, String component, Supplier<TaskResponse> next) {
            seen.add(context.getCaseId() + ":" + component);
            return next.get();
        }

        public RouteResponse aroundRoute(WorkflowContext context, String component, Supplier<RouteResponse> next) {
            seen.add(context.getCaseId() + ":" + component);
            return next.get();
        }
    }

    @Autowired WorkflowEngine engine;
    @Autowired Recorder recorder;
    String caseId;

    @BeforeEach
    void newCase() {
        caseId = "c" + UUID.randomUUID().toString().replace("-", "");
    }

    private List<String> stepsOf(String id) {
        return recorder.seen.stream().filter(s -> s.startsWith(id + ":")).map(s -> s.substring(id.length() + 1)).toList();
    }

    @Test
    void aBareJourneyRunsToTheEndThroughTheRouteAndTheInterceptor() {
        WorkflowContext context = engine.startWorkflow(caseId, WorkflowEngine.parseDefinition(JOURNEY), Map.of("amount", 10));

        assertThat(engine.statusOf(context)).isEqualTo(CaseStatus.COMPLETED);
        assertThat(stepsOf(caseId)).containsExactly("prepare", "amountRoute", "finish");
        assertThat(context.getProcessVariables().getBoolean("prepared")).isTrue();
    }

    @Test
    void aPendedCaseIsPendingThenFailsInTheErrorWorkBasket() {
        WorkflowContext context = engine.startWorkflow(
                caseId, WorkflowEngine.parseDefinition("{\"journey\": " + JOURNEY + "}"), Map.of("amount", 5000));

        assertThat(engine.statusOf(context)).isEqualTo(CaseStatus.PENDING);
        assertThat(context.getPendWorkBasket()).isEqualTo("reviewers");

        context = engine.resumeWorkflow(caseId, Map.of("reviewed", true));

        assertThat(engine.statusOf(context)).isEqualTo(CaseStatus.FAILED);
        assertThat(context.getProcessVariables().getBoolean("reviewed")).isTrue();
        assertThat(context.getPendWorkBasket()).isEqualTo(StepResponses.errorWorkBasket()).isEqualTo("workflow_error");
        assertThat(stepsOf(caseId)).containsExactly("prepare", "amountRoute", "review", "failing");
    }

    @Test
    void caseInfoReportsThePersistedStateOfACase() {
        assertThat(engine.caseInfo(caseId)).isEmpty();

        engine.startWorkflow(caseId, WorkflowEngine.parseDefinition(JOURNEY), Map.of("amount", 5000));
        CaseInfo pending = engine.caseInfo(caseId).orElseThrow();
        assertThat(pending.status()).isEqualTo(CaseStatus.PENDING);
        assertThat(pending.workBasket()).isEqualTo("reviewers");
        assertThat(pending.step()).isEqualTo("review");
        assertThat(pending.variables().getInteger("amount")).isEqualTo(5000);

        engine.resumeWorkflow(caseId);
        CaseInfo failed = engine.caseInfo(caseId).orElseThrow();
        assertThat(failed.status()).isEqualTo(CaseStatus.FAILED);
        assertThat(failed.step()).isEqualTo("failing");
        assertThat(failed.error()).isEqualTo("boom");
    }

    @Test
    void aCancelledCaseCannotBeResumed() {
        engine.startWorkflow(caseId, WorkflowEngine.parseDefinition(JOURNEY), Map.of("amount", 5000));

        assertThat(engine.cancelWorkflow(caseId)).isTrue();

        CaseInfo cancelled = engine.caseInfo(caseId).orElseThrow();
        assertThat(cancelled.status()).isEqualTo(CaseStatus.CANCELLED);
        assertThat(cancelled.workBasket()).isNull();
        assertThatThrownBy(() -> engine.resumeWorkflow(caseId)).hasMessageContaining("already completed");
        assertThat(engine.cancelWorkflow(caseId)).isFalse();
        assertThat(stepsOf(caseId)).doesNotContain("failing");
    }

    @Test
    void aCompletedCaseIsNotCancelled() {
        engine.startWorkflow(caseId, WorkflowEngine.parseDefinition(JOURNEY), Map.of("amount", 1));

        assertThat(engine.cancelWorkflow(caseId)).isFalse();
        assertThat(engine.caseInfo(caseId).orElseThrow().status()).isEqualTo(CaseStatus.COMPLETED);
        assertThatThrownBy(() -> engine.cancelWorkflow("unknown")).isInstanceOf(IllegalArgumentException.class);
    }

    @Autowired UsesEngine usesEngine;

    @Test
    void aTaskMayDependOnTheEngine() {
        assertThat(usesEngine.engine()).isSameAs(engine);
    }

    @Test
    void invalidJourneyJsonIsRejected() {
        assertThatThrownBy(() -> WorkflowEngine.parseDefinition("not json")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkflowEngine.parseDefinition(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> WorkflowEngine.parseDefinition("[]")).isInstanceOf(IllegalArgumentException.class);
    }

    @Route("notARoute")
    static class NotARoute {}

    @Test
    void aRouteBeanThatImplementsNoRouteInterfaceFailsAtStartup() {
        try (GenericApplicationContext context = new GenericApplicationContext()) {
            context.registerBean("notARoute", NotARoute.class);
            context.refresh();

            assertThatThrownBy(() -> new TaskScanner(context).init())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("@Route");
        }
    }
}
