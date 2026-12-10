package rgt.kraqus.export;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import rgt.kraqus.calc.CandleDTO;
import weka.core.Attribute;
import weka.core.Instances;

class AdditionalIndicatorExportSchemaTest {

    @Test
    void extendedExportReadsAtrFromStandaloneIndicator() {
        ExportOneCandleService exporter = new ExportOneCandleService();
        CandleDTO candle = new CandleDTO(new Date(0));
        candle.getAtr().setTr(new BigDecimal("4.25"));
        candle.getAtr().setAtr14(new BigDecimal("12.5"));

        Instances pending = exporter.toInstances(ExportType.OneCandleIndicators, candle);
        assertEquals(4.25, pending.instance(0).value(pending.attribute("tr")));
        assertTrue(pending.instance(0).isMissing(pending.attribute("atr14")));

        candle.getAtr().setCalcAtr(true);
        Instances calculated = exporter.toInstances(ExportType.OneCandleIndicators, candle);
        assertEquals(12.5, calculated.instance(0).value(calculated.attribute("atr14")));

        candle.setAtr(null);
        Instances legacy = exporter.toInstances(ExportType.OneCandleIndicators, candle);
        assertTrue(legacy.instance(0).isMissing(legacy.attribute("atr14")));
    }

    @Test
    void extendedOneCandleSchemaContainsOnlyAtrFieldsAndKeepsTradeLast() throws Exception {
        ExportOneCandleService exporter = new ExportOneCandleService();
        Method getAttributes = ExportOneCandleService.class.getDeclaredMethod("getAttributes", boolean.class);
        getAttributes.setAccessible(true);
        @SuppressWarnings("unchecked")
        ArrayList<Attribute> original = (ArrayList<Attribute>) getAttributes.invoke(exporter, false);
        @SuppressWarnings("unchecked")
        ArrayList<Attribute> extended = (ArrayList<Attribute>) getAttributes.invoke(exporter, true);

        assertEquals(original.size() + 2, extended.size());
        assertEquals("trade", extended.get(extended.size() - 1).name());
        List<String> names = extended.stream().map(Attribute::name).toList();
        for (String name : List.of("tr", "atr14")) {
            assertTrue(names.contains(name), "Missing WEKA attribute: " + name);
        }
        for (String name : List.of(
                "stochK14", "stochD14", "stochRSI14", "williamsR14",
                "obv", "mfi14", "cmf20", "adLine",
                "fractalDown", "fractalUp", "barsSinceFractalDown", "barsSinceFractalUp",
                "distSwingLow", "distSwingHigh", "bullHammer", "bearShootingStar",
                "bullEngulfing", "bearEngulfing", "doji", "bollingerPctB", "donchianPctB20",
                "plusDI14", "minusDI14", "adx14", "adx28", "adxFalling", "priceSlope14",
                "rsiSlope14", "macdHistSlope14", "bullDiv", "bearDiv", "macdBullDiv",
                "macdBearDiv", "psar", "psarBull", "psarFlip", "roc5", "roc10", "roc20")) {
            assertTrue(!names.contains(name), "Removed indicator attribute should not be exported: " + name);
        }
    }
}
