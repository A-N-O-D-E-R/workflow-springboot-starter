package com.anode.workflow.spring.autoconfigure.storage;

import com.anode.workflow.storage.WorkflowStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for in-memory storage implementation.
 */
class MemoryStorageTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();
    private WorkflowStore storage;

    @BeforeEach
    void setUp() {
        contextRunner
            .withPropertyValues(
                "workflow.engines[0].name=test-engine",
                "workflow.engines[0].storage.type=memory"
            )
            .withUserConfiguration(MemoryStorageConfiguration.class)
            .run(context -> {
                storage = context.getBean("memoryCommonService", WorkflowStore.class);
            });
    }

    @Test
    void shouldSaveAndGetObject() {
        TestEntity entity = new TestEntity("1", "test-name");

        storage.saveOrUpdate("1", entity);
        TestEntity retrieved = storage.get(TestEntity.class, "1");

        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getId()).isEqualTo("1");
        assertThat(retrieved.getName()).isEqualTo("test-name");
    }

    @Test
    void shouldSaveOrUpdateExistingObject() {
        TestEntity entity1 = new TestEntity("1", "original");
        storage.saveOrUpdate("1", entity1);

        TestEntity entity2 = new TestEntity("1", "updated");
        storage.saveOrUpdate("1", entity2);

        TestEntity retrieved = storage.get(TestEntity.class, "1");
        assertThat(retrieved.getName()).isEqualTo("updated");
    }

    @Test
    void shouldReturnNullForNonExistentObject() {
        TestEntity retrieved = storage.get(TestEntity.class, "999");
        assertThat(retrieved).isNull();
    }

    @Test
    void shouldReturnNullForWrongType() {
        TestEntity entity = new TestEntity("1", "test");
        storage.saveOrUpdate("1", entity);

        AnotherEntity retrieved = storage.get(AnotherEntity.class, "1");
        assertThat(retrieved).isNull();
    }

    @Test
    void shouldIncrementCounter() {
        long value1 = storage.incrCounter("counter1");
        long value2 = storage.incrCounter("counter1");
        long value3 = storage.incrCounter("counter1");

        assertThat(value1).isEqualTo(1);
        assertThat(value2).isEqualTo(2);
        assertThat(value3).isEqualTo(3);
    }

    @Test
    void shouldMaintainSeparateCounters() {
        long counter1_1 = storage.incrCounter("counter1");
        long counter2_1 = storage.incrCounter("counter2");
        long counter1_2 = storage.incrCounter("counter1");

        assertThat(counter1_1).isEqualTo(1);
        assertThat(counter2_1).isEqualTo(1);
        assertThat(counter1_2).isEqualTo(2);
    }

    // Test entity classes

    public static class TestEntity {
        private String id;
        private String name;

        public TestEntity() {
        }

        public TestEntity(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    public static class AnotherEntity {
        private String id;
        private int value;

        public AnotherEntity() {
        }

        public AnotherEntity(String id, int value) {
            this.id = id;
            this.value = value;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public int getValue() {
            return value;
        }

        public void setValue(int value) {
            this.value = value;
        }
    }
}
