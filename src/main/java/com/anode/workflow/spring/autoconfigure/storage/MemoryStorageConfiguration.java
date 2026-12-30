package com.anode.workflow.spring.autoconfigure.storage;

import com.anode.workflow.spring.autoconfigure.condition.ConditionalOnStorageType;
import com.anode.workflow.spring.autoconfigure.properties.StorageProperties.StorageType;
import com.anode.workflow.storage.WorkflowStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.Serializable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory storage configuration for workflow engine.
 *
 * <p>This bean is only created when at least one engine is configured to use memory storage:
 * <pre>
 * workflow:
 *   engines:
 *     - name: my-engine
 *       storage:
 *         type: memory
 * </pre>
 *
 * <p><b>WARNING:</b> This is suitable for testing and development only.
 * All data is lost when the application restarts.
 */
@Configuration
@ConditionalOnStorageType(StorageType.MEMORY)
public class MemoryStorageConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(MemoryStorageConfiguration.class);

    @Bean
    @ConditionalOnMissingBean(name = "memoryCommonService")
    public WorkflowStore memoryCommonService() {
        logger.warn("Configuring IN-MEMORY storage for workflow engine");
        logger.warn("  ⚠️  All workflow data will be lost on application restart");
        logger.warn("  ⚠️  Use only for development and testing");

        return new MemoryWorkflowStore();
    }

    /** {@link WorkflowStore} over concurrent maps; objects are kept by reference. */
    private static class MemoryWorkflowStore implements WorkflowStore {
        private final Map<Serializable, Object> storage = new ConcurrentHashMap<>();
        private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();

        @Override
        public void saveOrUpdate(Serializable id, Object object) {
            storage.put(id, object);
        }

        @Override
        public <T> T get(Class<T> objectClass, Serializable id) {
            Object obj = storage.get(id);
            return objectClass.isInstance(obj) ? objectClass.cast(obj) : null;
        }

        @Override
        public long incrCounter(String counterName) {
            return counters.computeIfAbsent(counterName, k -> new AtomicLong()).incrementAndGet();
        }
    }
}
