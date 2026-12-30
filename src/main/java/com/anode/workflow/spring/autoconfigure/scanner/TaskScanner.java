package com.anode.workflow.spring.autoconfigure.scanner;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import com.anode.workflow.entities.steps.InvokableRoute;
import com.anode.workflow.entities.steps.InvokableTask;
import com.anode.workflow.spring.autoconfigure.annotations.Route;
import com.anode.workflow.spring.autoconfigure.annotations.Task;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualRoute;
import com.anode.workflow.spring.autoconfigure.runtime.ContextualTask;
import com.anode.workflow.spring.autoconfigure.util.BeanNameValidator;

import jakarta.annotation.PostConstruct;

/**
 * Indexes the {@link Task} beans of the context, and checks the {@link Route} beans implement a route
 * interface.
 *
 * <p>This component automatically discovers all task implementations during application startup
 * and makes them available for workflow execution. Tasks can be looked up either by their
 * Spring bean name or by their configured task name.
 *
 * <p><b>Usage:</b> Tasks are automatically registered when annotated with {@code @Task}:
 * <pre>
 * {@literal @}Task(name = "myTask")
 * public class MyTask implements InvokableTask {
 *     // implementation
 * }
 * </pre>
 *
 * @see Task
 * @see TaskDescriptor
 * @see InvokableTask
 */
@Component
public class TaskScanner {

    private final ApplicationContext context;

    /** Registry of tasks indexed by Spring bean name */
    private final Map<String, TaskDescriptor> registry = new HashMap<>();

    /** Index of tasks by their configured task name for faster lookup */
    private final Map<String, TaskDescriptor> taskNameIndex = new HashMap<>();

    /**
     * Constructs a TaskScanner with the given application context.
     *
     * @param context the Spring application context
     */
    public TaskScanner(ApplicationContext context) {
        this.context = context;
    }

    /**
     * Initializes the scanner by performing classpath scanning for {@code @Task} annotations.
     * This method is automatically called after bean construction.
     */
    @PostConstruct
    public void init() {
        scan();
    }

    /**
     * Returns an unmodifiable view of all registered tasks.
     *
     * @return map of bean names to task descriptors
     */
    public Map<String, TaskDescriptor> getRegistry() {
        return Collections.unmodifiableMap(registry);
    }

    /**
     * Retrieves a task descriptor by its Spring bean name.
     *
     * @param beanName the Spring bean name
     * @return the task descriptor, or null if not found
     */
    public TaskDescriptor getByBeanName(String beanName) {
        return registry.get(beanName);
    }

    /**
     * Retrieves a task descriptor by its configured task name.
     *
     * @param taskName the task name (from {@link Task#name()})
     * @return the task descriptor, or null if not found
     */
    public TaskDescriptor getByTaskName(String taskName) {
        return taskNameIndex.get(taskName);
    }

    /**
     * Indexes the context's {@code @Task} beans and checks its {@code @Route} beans. {@code @Task}
     * and {@code @Route} are {@code @Component}s, so Spring's own component scanning already found
     * them. Only bean definitions are read: the beans are not created here, so a task may depend
     * on beans that depend on the {@code WorkflowEngine}.
     */
    private void scan() {
        for (String beanName : context.getBeanNamesForAnnotation(Task.class)) {
            Class<?> clazz = typeOf(beanName);
            Task annotation = context.findAnnotationOnBean(beanName, Task.class);

            BeanNameValidator.validate(beanName, clazz);
            if (!InvokableTask.class.isAssignableFrom(clazz) && !ContextualTask.class.isAssignableFrom(clazz)) {
                throw new IllegalStateException("Bean '" + beanName
                        + "' is annotated with @Task but implements neither InvokableTask nor ContextualTask");
            }

            String taskName = clazz.getSimpleName().toLowerCase(Locale.ROOT);
            TaskDescriptor descriptor =
                    new TaskDescriptor(taskName, beanName, annotation.order(), annotation.userData());
            registry.put(beanName, descriptor);
            taskNameIndex.put(taskName, descriptor);
        }
        for (String beanName : context.getBeanNamesForAnnotation(Route.class)) {
            Class<?> clazz = typeOf(beanName);
            BeanNameValidator.validate(beanName, clazz);
            if (!InvokableRoute.class.isAssignableFrom(clazz) && !ContextualRoute.class.isAssignableFrom(clazz)) {
                throw new IllegalStateException("Bean '" + beanName
                        + "' is annotated with @Route but implements neither InvokableRoute nor ContextualRoute");
            }
        }
    }

    private Class<?> typeOf(String beanName) {
        Class<?> type = context.getType(beanName, false);
        if (type == null) {
            throw new IllegalStateException("Cannot determine the type of workflow bean '" + beanName + "'");
        }
        return ClassUtils.getUserClass(type);
    }

    public record TaskDescriptor(
            String taskName,
            String beanName,
            int order,
            String userData
    ) {}
}
