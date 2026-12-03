package api.config;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BatchExecutorConfiguration {
    @Bean(destroyMethod = "shutdown")
    public ThreadPoolExecutor batchExecutor(
            @Value("${api.batch.pool-size:4}") int poolSize,
            @Value("${api.batch.queue-capacity:128}") int queueCapacity) {
        if (poolSize < 1 || queueCapacity < 1) {
            throw new IllegalArgumentException("api.batch.pool-size and api.batch.queue-capacity must be positive");
        }
        return new ThreadPoolExecutor(poolSize, poolSize, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), new ThreadPoolExecutor.CallerRunsPolicy());
    }
}
