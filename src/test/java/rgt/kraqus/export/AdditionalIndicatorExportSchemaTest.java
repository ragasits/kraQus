package rgt.kraqus.export;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import weka.core.Attribute;

class AdditionalIndicatorExportSchemaTest {

    @Test
    void extendedOneCandleSchemaContainsAllNewIndicatorsAndKeepsTradeLast() throws Exception {
        ExportOneCandleService exporter = new ExportOneCandleService();
        Method getAttributes = ExportOneCandleService.class.getDeclaredMethod("getAttributes", boolean.class);
        getAttributes.setAccessible(true);
        @SuppressWarnings("unchecked")
        ArrayList<Attribute> original = (ArrayList<Attribute>) getAttributes.invoke(exporter, false);
        @SuppressWarnings("unchecked")
        ArrayList<Attribute> extended = (ArrayList<Attribute>) getAttributes.invoke(exporter, true);

        assertEquals(original.size() + 40, extended.size());
        assertEquals("trade", extended.get(extended.size() - 1).name());
        List<String> names = extended.stream().map(Attribute::name).toList();
        for (String name : List.of(
                "atr14", "plusDI14", "minusDI14", "adx14", "adx28", "adxFalling",
                "stochK14", "stochD14", "stochRSI14", "williamsR14",
                "obv", "mfi14", "cmf20", "adLine", "priceSlope14", "rsiSlope14",
                "macdHistSlope14", "bullDiv", "bearDiv", "macdBullDiv", "macdBearDiv",
                "fractalDown", "fractalUp", "barsSinceFractalDown", "barsSinceFractalUp",
                "distSwingLow", "distSwingHigh", "bullHammer", "bearShootingStar",
                "bullEngulfing", "bearEngulfing", "doji", "psar", "psarBull", "psarFlip",
                "bollingerPctB", "donchianPctB20", "roc5", "roc10", "roc20")) {
            assertTrue(names.contains(name), "Missing WEKA attribute: " + name);
        }
    }
}
