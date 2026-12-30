package com.anode.workflow.spring.autoconfigure.storage;

import com.anode.workflow.storage.WorkflowJson;
import com.anode.workflow.storage.WorkflowStore;
import java.io.Serializable;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * {@link WorkflowStore} over two PostgreSQL tables: {@code (doc_key, kind, content)} JSON documents
 * and {@code (counter_key, value)} counters.
 *
 * <p>Each call runs in the caller's transaction when there is one (Spring-managed {@code
 * DataSource}), otherwise in its own.
 */
public class JdbcWorkflowStore implements WorkflowStore {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?");

    private final JdbcClient jdbc;
    private final String upsertDocument;
    private final String selectDocument;
    private final String incrementCounter;

    public JdbcWorkflowStore(JdbcClient jdbc, String documentTable, String counterTable) {
        this.jdbc = jdbc;
        String documents = identifier(documentTable);
        String counters = identifier(counterTable);
        upsertDocument = "INSERT INTO " + documents + " (doc_key, kind, content) VALUES (:key, :kind, :content)"
                + " ON CONFLICT (doc_key) DO UPDATE SET kind = EXCLUDED.kind, content = EXCLUDED.content, updated_at = now()";
        selectDocument = "SELECT content FROM " + documents + " WHERE doc_key = :key";
        incrementCounter = "INSERT INTO " + counters + " (counter_key, value) VALUES (:key, 1)"
                + " ON CONFLICT (counter_key) DO UPDATE SET value = " + counters + ".value + 1 RETURNING value";
    }

    /** Table names come from configuration but end up in SQL text: accept plain identifiers only. */
    private static String identifier(String name) {
        if (name == null || !IDENTIFIER.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid table name: " + name);
        }
        return name;
    }

    @Override
    public void saveOrUpdate(Serializable id, Object object) {
        jdbc.sql(upsertDocument)
                .param("key", id.toString())
                .param("kind", WorkflowJson.kindOf(object).name())
                .param("content", WorkflowJson.write(object))
                .update();
    }

    @Override
    public <T> T get(Class<T> objectClass, Serializable id) {
        return jdbc.sql(selectDocument).param("key", id.toString()).query(String.class).optional()
                .map(json -> WorkflowJson.read(json, objectClass))
                .orElse(null);
    }

    @Override
    public long incrCounter(String key) {
        return jdbc.sql(incrementCounter).param("key", key).query(Long.class).single();
    }
}
