package com.bikeassembly.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;

import java.util.Properties;

/** Counts MyBatis statements for the training performance report. */
@Intercepts({
        @Signature(type = Executor.class, method = "query", args = {
                MappedStatement.class, Object.class, org.apache.ibatis.session.RowBounds.class,
                org.apache.ibatis.session.ResultHandler.class}),
        @Signature(type = Executor.class, method = "update", args = {
                MappedStatement.class, Object.class})
})
public class TrainingSqlMetrics implements Interceptor {
    private final Counter queries;
    private final Counter updates;

    public TrainingSqlMetrics(MeterRegistry registry) {
        this.queries = registry.counter("training.sql.queries");
        this.updates = registry.counter("training.sql.updates");
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        if ("query".equals(invocation.getMethod().getName())) queries.increment();
        else updates.increment();
        return invocation.proceed();
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
        // No external configuration is required for this training-only counter.
    }
}
