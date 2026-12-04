package api.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.ThreadPoolExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/** Tests that the batch worker pool is shut down with its Spring context. */
class BatchExecutorLifecycleTest {

    /** Verifies closing the owning context shuts down its batch executor. */
    @Test
    void shutsDownBatchExecutorWhenApplicationContextCloses() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(BatchExecutorConfiguration.class);
        context.refresh();
        ThreadPoolExecutor executor = context.getBean(ThreadPoolExecutor.class);
        assertFalse(executor.isShutdown());
        context.close();
        assertTrue(executor.isShutdown());
    }
}
