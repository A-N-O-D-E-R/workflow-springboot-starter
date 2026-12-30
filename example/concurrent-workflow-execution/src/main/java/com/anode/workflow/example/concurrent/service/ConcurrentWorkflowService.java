package com.anode.workflow.example.concurrent.service;

import com.anode.workflow.entities.workflows.WorkflowContext;
import com.anode.workflow.example.concurrent.model.DataProcessingRequest;
import com.anode.workflow.example.concurrent.strategy.EngineSelectionStrategy;
import com.anode.workflow.spring.autoconfigure.runtime.CaseInfo;
import com.anode.workflow.spring.autoconfigure.runtime.CaseStatus;
import com.anode.workflow.spring.autoconfigure.runtime.WorkflowEngine;
import com.anode.workflow.spring.autoconfigure.runtime.WorkflowRuntimes;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

import static com.anode.workflow.example.concurrent.task.RequestVariables.*;

/**
 * Runs many processing workflows concurrently, spread over several engines.
 *
 * <p>{@link WorkflowEngine} uses a new {@code RuntimeService} for every operation, so cases with
 * different ids run concurrently without any locking or retry on the caller's side. The tasks are
 * stateless singleton beans: each case's data lives in its process variables.
 */
@Slf4j
@Service
public class ConcurrentWorkflowService {

    /** Steps of every processing case, by {@code @Task} bean name. */
    public static final List<String> STEPS =
            List.of("validateRequestTask", "processDataTask", "generateResultTask", "notifyUserTask");

    private final WorkflowEngine workflowEngine;
    private final Map<String, EngineSelectionStrategy> strategies;
    private final Executor executor;
    private final String[] availableEngines;

    @Value("${processing.engine-selection.strategy:ROUND_ROBIN}")
    private String defaultStrategyName;

    private final AtomicInteger totalWorkflowsStarted = new AtomicInteger();
    private final AtomicInteger totalWorkflowsCompleted = new AtomicInteger();
    private final AtomicInteger totalWorkflowsFailed = new AtomicInteger();
    private final Map<String, AtomicInteger> casesPerEngine = new ConcurrentHashMap<>();
    /** Engine of each request, to read its case back. */
    private final Map<String, String> engineOfRequest = new ConcurrentHashMap<>();

    public ConcurrentWorkflowService(
            WorkflowEngine workflowEngine,
            WorkflowRuntimes runtimes,
            Map<String, EngineSelectionStrategy> strategies,
            @Qualifier("taskExecutor") Executor executor) {
        this.workflowEngine = workflowEngine;
        this.strategies = strategies;
        this.executor = executor;
        // every configured engine (workflow.engines[n].name) takes part in the distribution
        this.availableEngines = runtimes.names().toArray(String[]::new);
    }

    /** Runs one request on the {@code taskExecutor} thread pool, using the default strategy. */
    @Async("taskExecutor")
    public CompletableFuture<CaseStatus> processRequestAsync(DataProcessingRequest request) {
        return CompletableFuture.completedFuture(process(request, defaultStrategyName));
    }

    /** Runs one request on the {@code taskExecutor} thread pool, using the given strategy. */
    @Async("taskExecutor")
    public CompletableFuture<CaseStatus> processRequestAsync(DataProcessingRequest request, String strategyName) {
        return CompletableFuture.completedFuture(process(request, strategyName));
    }

    /** Runs one request to its end on the calling thread. */
    public CaseStatus process(DataProcessingRequest request, String strategyName) {
        EngineSelectionStrategy strategy = getStrategy(strategyName);
        String engineName = strategy.selectEngine(request, availableEngines);
        log.info(">>> [{}] strategy {} -> engine {}", request.getRequestId(), strategy.getStrategyName(), engineName);

        engineOfRequest.put(request.getRequestId(), engineName);
        casesPerEngine.computeIfAbsent(engineName, e -> new AtomicInteger()).incrementAndGet();
        totalWorkflowsStarted.incrementAndGet();
        try {
            WorkflowContext ctx = workflowEngine.startWorkflow(
                    request.getRequestId(), engineName, STEPS, toVariables(request));
            CaseStatus status = workflowEngine.statusOf(ctx);
            (status == CaseStatus.COMPLETED ? totalWorkflowsCompleted : totalWorkflowsFailed).incrementAndGet();
            log.info("<<< [{}] {}", request.getRequestId(), status);
            return status;
        } catch (RuntimeException e) {
            log.error("!!! [{}] workflow failed", request.getRequestId(), e);
            totalWorkflowsFailed.incrementAndGet();
            return CaseStatus.FAILED;
        }
    }

    /** Runs all requests concurrently on the {@code taskExecutor} pool and waits for them. */
    public void processBatchConcurrently(List<DataProcessingRequest> requests) {
        log.info("Starting batch processing of {} requests concurrently", requests.size());
        long start = System.currentTimeMillis();

        List<CompletableFuture<CaseStatus>> futures = requests.stream()
                .map(r -> CompletableFuture.supplyAsync(() -> process(r, defaultStrategyName), executor))
                .toList();
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();

        long duration = System.currentTimeMillis() - start;
        log.info("Batch of {} requests completed in {}ms", requests.size(), duration);
    }

    /** Processes requests in successive concurrent batches, to bound the load. */
    public void processWithControlledConcurrency(List<DataProcessingRequest> requests, int batchSize) {
        log.info("Processing {} requests with batch size {}", requests.size(), batchSize);
        for (int i = 0; i < requests.size(); i += batchSize) {
            processBatchConcurrently(requests.subList(i, Math.min(i + batchSize, requests.size())));
        }
    }

    /** The persisted state of a request's case. */
    public Optional<CaseInfo> caseInfo(String requestId) {
        String engine = engineOfRequest.get(requestId);
        return engine == null ? Optional.empty() : workflowEngine.caseInfo(requestId, engine);
    }

    private static Map<String, Object> toVariables(DataProcessingRequest request) {
        return Map.of(
                USER_ID, String.valueOf(request.getUserId()),
                TYPE, request.getType() == null ? "DATA_ANALYSIS" : request.getType().name(),
                DATA_ITEMS, request.getDataItems() == null ? List.of() : List.copyOf(request.getDataItems()),
                PRIORITY, request.getPriority());
    }

    /** A strategy by its name (ROUND_ROBIN, PRIORITY_BASED...), the default one when unknown. */
    private EngineSelectionStrategy getStrategy(String strategyName) {
        return strategies.values().stream()
                .filter(s -> s.getStrategyName().equalsIgnoreCase(strategyName))
                .findFirst()
                .orElseGet(() -> {
                    log.warn("Strategy '{}' not found, using {}", strategyName, defaultStrategyName);
                    return strategies.values().stream()
                            .filter(s -> s.getStrategyName().equalsIgnoreCase(defaultStrategyName))
                            .findFirst()
                            .orElseThrow();
                });
    }

    public WorkflowStats getStats() {
        Map<String, Integer> perEngine = new TreeMap<>();
        casesPerEngine.forEach((engine, count) -> perEngine.put(engine, count.get()));
        return new WorkflowStats(
                totalWorkflowsStarted.get(),
                totalWorkflowsCompleted.get(),
                totalWorkflowsFailed.get(),
                totalWorkflowsStarted.get() - totalWorkflowsCompleted.get() - totalWorkflowsFailed.get(),
                perEngine);
    }

    public List<String> getAvailableStrategies() {
        return strategies.values().stream().map(EngineSelectionStrategy::getStrategyName).sorted().toList();
    }

    public String getDefaultStrategy() {
        return defaultStrategyName;
    }

    public String[] getAvailableEngines() {
        return availableEngines;
    }

    public void resetStats() {
        totalWorkflowsStarted.set(0);
        totalWorkflowsCompleted.set(0);
        totalWorkflowsFailed.set(0);
        casesPerEngine.clear();
    }

    public record WorkflowStats(
            int totalStarted,
            int totalCompleted,
            int totalFailed,
            int currentlyRunning,
            Map<String, Integer> casesPerEngine) {}
}
