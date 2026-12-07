package rgt.kraqus.web;

import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContextWrapper;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.microprofile.context.ManagedExecutor;
import org.junit.jupiter.api.Test;
import rgt.kraqus.MyException;
import rgt.kraqus.calc.AtrService;
import rgt.kraqus.prod.ProdService;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IndexBeanTest {

    private final Queue<Runnable> jobs = new ArrayDeque<>();

    @Test
    void pollsUntilRegenerationFinishesAndReportsCompletionOnce() throws ReflectiveOperationException {
        var bean = createBean(new ProdService() {
            @Override
            public void regenerateAllCandles() {
                // No database access.
            }
        });
        assertFalse(bean.isCandleJobPending());

        try (var request = new TestFacesContext()) {
            bean.onRegenerateCandle();
            bean.onRegenerateCandle();
            assertEquals(1, jobs.size());
            assertEquals("Candle regeneration started.", request.messages.getFirst().getSummary());
        }

        try (var request = new TestFacesContext()) {
            bean.onCandleJobPoll();
            assertTrue(bean.isCandleJobPending());
            assertTrue(request.messages.isEmpty());
        }

        jobs.remove().run(); // The worker runs without a Faces request.
        assertTrue(bean.isCandleJobPending());

        try (var request = new TestFacesContext()) {
            bean.onCandleJobPoll();
            bean.onCandleJobPoll();
            assertFalse(bean.isCandleJobPending());
            assertEquals(1, request.messages.size());
            assertEquals("Candle regeneration done.", request.messages.getFirst().getSummary());
        }
    }

    @Test
    void reportsRegenerationFailureAndStopsPolling() throws ReflectiveOperationException {
        var bean = createBean(new ProdService() {
            @Override
            public void regenerateAllCandles() throws MyException {
                throw new MyException("No trades to regenerate.");
            }
        });
        try (var request = new TestFacesContext()) {
            bean.onRegenerateCandle();
        }
        jobs.remove().run();

        try (var request = new TestFacesContext()) {
            bean.onCandleJobPoll();
            assertFalse(bean.isCandleJobPending());
            assertEquals(1, request.messages.size());
            var message = request.messages.getFirst();
            assertEquals(FacesMessage.SEVERITY_ERROR, message.getSeverity());
            assertEquals("No trades to regenerate.", message.getSummary());
        }
    }

    @Test
    void runsAtrInBackgroundAndBlocksOtherCandleJobsUntilResultIsReported() throws ReflectiveOperationException {
        var bean = createBean(null);
        var runs = new AtomicInteger();
        setAtrService(bean, new AtrService() {
            @Override
            public void calcOnlyAtr() {
                runs.incrementAndGet();
            }
        });

        try (var request = new TestFacesContext()) {
            bean.onCalcOnlyAtr();
            bean.onCalcOnlyAtr();
            bean.onRegenerateCandle();
            assertTrue(bean.isCandleJobPending());
            assertEquals(1, jobs.size());
            assertEquals(0, runs.get());
            assertEquals("ATR recalculation started.", request.messages.getFirst().getSummary());
        }

        jobs.remove().run();
        assertEquals(1, runs.get());
        assertTrue(bean.isCandleJobPending());

        try (var request = new TestFacesContext()) {
            bean.onCandleJobPoll();
            assertFalse(bean.isCandleJobPending());
            assertEquals("ATR recalculation done.", request.messages.getFirst().getSummary());
        }
    }

    @Test
    void reportsAtrFailureAndStopsPolling() throws ReflectiveOperationException {
        var bean = createBean(null);
        setAtrService(bean, new AtrService() {
            @Override
            public void calcOnlyAtr() {
                throw new IllegalStateException("Test failure");
            }
        });

        try (var request = new TestFacesContext()) {
            bean.onCalcOnlyAtr();
        }
        jobs.remove().run();

        try (var request = new TestFacesContext()) {
            bean.onCandleJobPoll();
            assertFalse(bean.isCandleJobPending());
            var message = request.messages.getFirst();
            assertEquals(FacesMessage.SEVERITY_ERROR, message.getSeverity());
            assertEquals("ATR recalculation failed.", message.getSummary());
        }
    }

    private void setAtrService(IndexBean bean, AtrService service) throws ReflectiveOperationException {
        var field = IndexBean.class.getDeclaredField("atrService");
        field.setAccessible(true);
        field.set(bean, service);
    }

    private IndexBean createBean(ProdService service) throws ReflectiveOperationException {
        var bean = new IndexBean();
        var field = IndexBean.class.getDeclaredField("prodService");
        field.setAccessible(true);
        field.set(bean, service);
        bean.executor = (ManagedExecutor) Proxy.newProxyInstance(ManagedExecutor.class.getClassLoader(),
                new Class<?>[]{ManagedExecutor.class}, (proxy, method, args) -> {
                    assertEquals("execute", method.getName());
                    jobs.add((Runnable) args[0]);
                    return null;
                });
        return bean;
    }

    private static class TestFacesContext extends FacesContextWrapper implements AutoCloseable {
        private final List<FacesMessage> messages = new ArrayList<>();

        TestFacesContext() {
            super(null);
            setCurrentInstance(this);
        }

        @Override
        public void addMessage(String clientId, FacesMessage message) {
            messages.add(message);
        }

        @Override
        public void close() {
            setCurrentInstance(null);
        }
    }
}
