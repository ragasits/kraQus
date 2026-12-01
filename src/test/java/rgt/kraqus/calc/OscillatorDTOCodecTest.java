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

class OscillatorDTOCodecTest {

    private final Codec<CandleDTO> codec = fromRegistries(
            MongoClientSettings.getDefaultCodecRegistry(),
            fromProviders(PojoCodecProvider.builder().automatic(true).build()))
            .get(CandleDTO.class);

    @Test
    void readsLegacyStatusAndWritesOnlyCalcOscillator() {
        CandleDTO candle = decode("{ calculated: true }");
        assertTrue(candle.getOscillatorIndicators().isCalcOscillator());
        assertFalse(decode("{ calculated: false }").getOscillatorIndicators().isCalcOscillator());

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), candle, EncoderContext.builder().build());
        BsonDocument oscillator = encoded.getDocument("oscillatorIndicators");
        assertTrue(oscillator.getBoolean("calcOscillator").getValue());
        assertFalse(oscillator.containsKey("calculated"));
        assertFalse(oscillator.containsKey("calcOscillatorSet"));
    }

    @Test
    void calcOscillatorTakesPrecedenceRegardlessOfFieldOrder() {
        assertFalse(decode("{ calculated: true, calcOscillator: false }").getOscillatorIndicators().isCalcOscillator());
        assertFalse(decode("{ calcOscillator: false, calculated: true }").getOscillatorIndicators().isCalcOscillator());
        assertTrue(decode("{ calcOscillator: true }").getOscillatorIndicators().isCalcOscillator());
    }

    private CandleDTO decode(String oscillatorDocument) {
        BsonDocument candle = new BsonDocument("oscillatorIndicators", BsonDocument.parse(oscillatorDocument));
        return codec.decode(new BsonDocumentReader(candle), DecoderContext.builder().build());
    }
}
