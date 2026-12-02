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
    void readsCandlesWithLegacyAtrWithoutWritingItBack() {
        BsonDocument legacy = BsonDocument.parse("""
                { "atr": { "calcAtr": true, "atrValue": 13 },
                  "trendIndicators": { "atr14": { "$numberDecimal": "12.5" } } }
                """);
        CandleDTO candle = codec.decode(new BsonDocumentReader(legacy), DecoderContext.builder().build());
        assertEquals(new BigDecimal("12.5"), candle.getTrendIndicators().getAtr14());

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), candle, EncoderContext.builder().build());
        assertFalse(encoded.containsKey("atr"));
        assertTrue(encoded.getDocument("trendIndicators").containsKey("atr14"));
    }

    private CandleDTO decode(String trendDocument) {
        BsonDocument candle = new BsonDocument("trendIndicators", BsonDocument.parse(trendDocument));
        return codec.decode(new BsonDocumentReader(candle), DecoderContext.builder().build());
    }
}
