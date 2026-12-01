package rgt.kraqus.calc;

import com.mongodb.MongoClientSettings;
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

    private CandleDTO decode(String trendDocument) {
        BsonDocument candle = new BsonDocument("trendIndicators", BsonDocument.parse(trendDocument));
        return codec.decode(new BsonDocumentReader(candle), DecoderContext.builder().build());
    }
}
