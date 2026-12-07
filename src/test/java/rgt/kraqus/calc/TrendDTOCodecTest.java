package rgt.kraqus.calc;

import com.mongodb.MongoClientSettings;
import java.math.BigDecimal;
import org.bson.BsonDocument;
import org.bson.BsonDocumentReader;
import org.bson.BsonDocumentWriter;
import org.bson.codecs.Codec;
import org.bson.codecs.DecoderContext;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.pojo.PojoCodecProvider;
import org.junit.jupiter.api.Test;
import static org.bson.codecs.configuration.CodecRegistries.fromProviders;
import static org.bson.codecs.configuration.CodecRegistries.fromRegistries;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrendDTOCodecTest {

    private final Codec<CandleDTO> codec = fromRegistries(
            MongoClientSettings.getDefaultCodecRegistry(),
            fromProviders(PojoCodecProvider.builder().automatic(true).build()))
            .get(CandleDTO.class);

    @Test
    void readsLegacyTrendStatusAndWritesOnlyCalcTrend() {
        CandleDTO candle = decode("{ calculated: true }");
        assertTrue(candle.getTrendIndicators().isCalcTrend());
        assertFalse(decode("{ calculated: false }").getTrendIndicators().isCalcTrend());

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), candle, EncoderContext.builder().build());
        BsonDocument trend = encoded.getDocument("trendIndicators");
        assertTrue(trend.getBoolean("calcTrend").getValue());
        assertFalse(trend.containsKey("calculated"));
        assertFalse(trend.containsKey("calcTrendSet"));
    }

    @Test
    void calcTrendTakesPrecedenceRegardlessOfFieldOrder() {
        assertFalse(decode("{ calculated: true, calcTrend: false }").getTrendIndicators().isCalcTrend());
        assertFalse(decode("{ calcTrend: false, calculated: true }").getTrendIndicators().isCalcTrend());
        assertTrue(decode("{ calcTrend: true }").getTrendIndicators().isCalcTrend());
    }

    @Test
    void ignoresLegacyTrendAtrAndPreservesStandaloneAtr() {
        BsonDocument legacy = BsonDocument.parse("""
                { "atr": { "calcAtr": true, "atrValue": 13, "atr14": { "$numberDecimal": "15.5" } },
                  "trendIndicators": { "atr14": { "$numberDecimal": "12.5" },
                                       "plusDI14": { "$numberDecimal": "20.0" } } }
                """);
        CandleDTO candle = codec.decode(new BsonDocumentReader(legacy), DecoderContext.builder().build());
        assertTrue(candle.getAtr().isCalcAtr());
        assertEquals(new BigDecimal("15.5"), candle.getAtr().getAtr14());
        assertEquals(new BigDecimal("20.0"), candle.getTrendIndicators().getPlusDI14());

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), candle, EncoderContext.builder().build());
        assertFalse(encoded.getDocument("trendIndicators").containsKey("atr14"));
        assertFalse(encoded.getDocument("atr").containsKey("atrValue"));
        assertEquals(new BigDecimal("15.5"), encoded.getDocument("atr")
                .getDecimal128("atr14").getValue().bigDecimalValue());
    }

    private CandleDTO decode(String trendDocument) {
        BsonDocument candle = new BsonDocument("trendIndicators", BsonDocument.parse(trendDocument));
        return codec.decode(new BsonDocumentReader(candle), DecoderContext.builder().build());
    }
}
