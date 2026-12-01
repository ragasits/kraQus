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

class VolumeDTOCodecTest {

    private final Codec<CandleDTO> codec = fromRegistries(
            MongoClientSettings.getDefaultCodecRegistry(),
            fromProviders(PojoCodecProvider.builder().automatic(true).build()))
            .get(CandleDTO.class);

    @Test
    void readsLegacyStatusAndWritesOnlyCalcVolume() {
        CandleDTO candle = decode("{ calculated: true }");
        assertTrue(candle.getVolumeIndicators().isCalcVolume());
        assertFalse(decode("{ calculated: false }").getVolumeIndicators().isCalcVolume());

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), candle, EncoderContext.builder().build());
        BsonDocument volume = encoded.getDocument("volumeIndicators");
        assertTrue(volume.getBoolean("calcVolume").getValue());
        assertFalse(volume.containsKey("calculated"));
        assertFalse(volume.containsKey("calcVolumeSet"));
    }

    @Test
    void calcVolumeTakesPrecedenceRegardlessOfFieldOrder() {
        assertFalse(decode("{ calculated: true, calcVolume: false }").getVolumeIndicators().isCalcVolume());
        assertFalse(decode("{ calcVolume: false, calculated: true }").getVolumeIndicators().isCalcVolume());
        assertTrue(decode("{ calcVolume: true }").getVolumeIndicators().isCalcVolume());
    }

    private CandleDTO decode(String volumeDocument) {
        BsonDocument candle = new BsonDocument("volumeIndicators", BsonDocument.parse(volumeDocument));
        return codec.decode(new BsonDocumentReader(candle), DecoderContext.builder().build());
    }
}
