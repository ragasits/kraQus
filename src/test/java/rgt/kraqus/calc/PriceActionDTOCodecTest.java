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

class PriceActionDTOCodecTest {

    private final Codec<CandleDTO> codec = fromRegistries(
            MongoClientSettings.getDefaultCodecRegistry(),
            fromProviders(PojoCodecProvider.builder().automatic(true).build()))
            .get(CandleDTO.class);

    @Test
    void readsLegacyStatusAndWritesOnlyCalcPriceAction() {
        CandleDTO candle = decode("{ calculated: true }");
        assertTrue(candle.getPriceActionIndicators().isCalcPriceAction());
        assertFalse(decode("{ calculated: false }").getPriceActionIndicators().isCalcPriceAction());

        BsonDocument encoded = new BsonDocument();
        codec.encode(new BsonDocumentWriter(encoded), candle, EncoderContext.builder().build());
        BsonDocument priceAction = encoded.getDocument("priceActionIndicators");
        assertTrue(priceAction.getBoolean("calcPriceAction").getValue());
        assertFalse(priceAction.containsKey("calculated"));
        assertFalse(priceAction.containsKey("calcPriceActionSet"));
    }

    @Test
    void calcPriceActionTakesPrecedenceRegardlessOfFieldOrder() {
        assertFalse(decode("{ calculated: true, calcPriceAction: false }").getPriceActionIndicators().isCalcPriceAction());
        assertFalse(decode("{ calcPriceAction: false, calculated: true }").getPriceActionIndicators().isCalcPriceAction());
        assertTrue(decode("{ calcPriceAction: true }").getPriceActionIndicators().isCalcPriceAction());
    }

    private CandleDTO decode(String priceActionDocument) {
        BsonDocument candle = new BsonDocument("priceActionIndicators", BsonDocument.parse(priceActionDocument));
        return codec.decode(new BsonDocumentReader(candle), DecoderContext.builder().build());
    }
}
