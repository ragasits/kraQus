package rgt.kraqus.calc;

import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoCollection;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.bson.BsonDocument;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import rgt.kraqus.MyConfig;

class AtrServiceTest {

    @Test
    void resetsCalculatedFlagsBeforeCallingCalculateAtr() {
        List<String> calls = new ArrayList<>();
        MyConfig config = withCollection((proxy, method, args) -> {
            assertEquals("updateMany", method.getName());
            assertEquals(BsonDocument.parse("{ 'atr.calcAtr': true }"), ((Bson) args[0]).toBsonDocument());
            assertEquals(BsonDocument.parse("{ $set: { 'atr.calcAtr': false } }"), ((Bson) args[1]).toBsonDocument());
            calls.add("reset");
            return null;
        });
        AtrService service = new AtrService() {
            @Override
            public void calculateAtr() {
                calls.add("calculate");
            }
        };
        service.config = config;

        service.calcOnlyAtr();

        assertEquals(List.of("reset", "calculate"), calls);
    }

    @Test
    void selectsCalculatedCandlesWithFalseOrMissingAtrFlag() {
        AtrService service = new AtrService();
        service.config = withCollection((proxy, method, args) -> {
            assertEquals("find", method.getName());
            assertEquals(BsonDocument.parse("{ $and: [{ calcCandle: true }, { 'atr.calcAtr': { $ne: true } }] }"),
                    ((Bson) args[0]).toBsonDocument());
            return Proxy.newProxyInstance(FindIterable.class.getClassLoader(), new Class<?>[]{FindIterable.class},
                    (iterable, operation, parameters) -> switch (operation.getName()) {
                        case "sort" -> iterable;
                        case "into" -> parameters[0];
                        default -> throw new AssertionError(operation.getName());
                    });
        });

        service.calculateAtr();
    }

    private static MyConfig withCollection(InvocationHandler handler) {
        @SuppressWarnings("unchecked")
        MongoCollection<CandleDTO> collection = (MongoCollection<CandleDTO>) Proxy.newProxyInstance(
                MongoCollection.class.getClassLoader(), new Class<?>[]{MongoCollection.class}, handler);
        return new MyConfig() {
            @Override
            public MongoCollection<CandleDTO> getCandleColl() {
                return collection;
            }
        };
    }
}
