package rgt.kraqus.web;

import jakarta.faces.context.FacesContextWrapper;
import java.util.HashMap;
import java.util.Map;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import rgt.kraqus.calc.CandleDTO;
import rgt.kraqus.calc.CandleService;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class CandleBeanTest {

    @Test
    void cachesDetailWithinRequestAndReloadsForNewSelectionOrRequest() throws ReflectiveOperationException {
        var service = new CountingCandleService();
        var bean = createBean(service);
        CandleDTO second;

        try (var request = new TestFacesContext()) {
            assertNull(bean.getDetail());
            assertEquals(0, service.lookups);
            bean.setSelectedIdHexa(new ObjectId().toHexString());
            CandleDTO first = bean.getDetail();
            assertSame(first, bean.getDetail());
            assertEquals(1, service.lookups);

            bean.setSelectedIdHexa(new ObjectId().toHexString());
            second = bean.getDetail();
            assertNotSame(first, second);
            assertSame(second, bean.getDetail());
            assertEquals(2, service.lookups);
        }

        try (var request = new TestFacesContext()) {
            assertNotSame(second, bean.getDetail());
            assertEquals(3, service.lookups);
        }
    }

    @Test
    void cachesMissingCandleWithinRequest() throws ReflectiveOperationException {
        var service = new CountingCandleService();
        var bean = createBean(service);
        bean.setSelectedIdHexa(service.missing.toHexString());

        try (var request = new TestFacesContext()) {
            assertNull(bean.getDetail());
            assertNull(bean.getDetail());
            assertEquals(1, service.lookups);
        }
    }

    private static CandleBean createBean(CandleService service) throws ReflectiveOperationException {
        var bean = new CandleBean();
        var field = CandleBean.class.getDeclaredField("candleService");
        field.setAccessible(true);
        field.set(bean, service);
        return bean;
    }

    private static class CountingCandleService extends CandleService {
        private final ObjectId missing = new ObjectId();
        private int lookups;

        @Override
        public CandleDTO get(ObjectId id) {
            lookups++;
            return missing.equals(id) ? null : new CandleDTO();
        }
    }

    private static class TestFacesContext extends FacesContextWrapper implements AutoCloseable {
        private final Map<Object, Object> attributes = new HashMap<>();

        TestFacesContext() {
            super(null);
            setCurrentInstance(this);
        }

        @Override
        public Map<Object, Object> getAttributes() {
            return attributes;
        }

        @Override
        public void close() {
            setCurrentInstance(null);
        }
    }
}
