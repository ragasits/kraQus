package rgt.kraqus.calc;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupedIndicatorsServiceTest {

    @Test
    void trendAndOscillatorServicesRespectWarmupPeriods() {
        int n = 60;
        double[] high = new double[n], low = new double[n], close = new double[n], rsi = new double[n];
        for (int i = 0; i < n; i++) {
            close[i] = 100 + i;
            high[i] = close[i] + 1;
            low[i] = close[i] - 1;
            rsi[i] = 40 + i;
        }

        double[] atr = IndicatorSupport.nanArray(n);
        TrendService.calculateAtr(high, low, close, 14, atr);
        double[][] dmi14 = TrendService.dmi(high, low, close, 14);
        double[] stochK = OscillatorService.stochasticK(high, low, close, 14);
        double[] stochRsi = OscillatorService.stochasticRsi(rsi, 14);

        assertTrue(Double.isNaN(atr[12]));
        assertEquals(2.0, atr[13], 1e-10);
        assertTrue(Double.isNaN(dmi14[2][27]));
        assertEquals(100.0, dmi14[2][28], 1e-10);
        assertTrue(Double.isNaN(stochK[12]));
        assertTrue(Double.isFinite(stochK[13]));
        assertEquals(1.0, stochRsi[13], 1e-10);
        assertNull(IndicatorSupport.decimal(Double.NaN));
        assertNull(IndicatorSupport.bool(Double.NaN));
    }

    @Test
    void priceActionFractalIsOnlyKnownAfterTwoConfirmationBars() {
        double[] high = {10, 11, 12, 11, 10};
        double[] low = {8, 7, 6, 7, 8};
        double[] close = {9, 9, 9, 9, 9};
        double[] down = IndicatorSupport.nanArray(5), up = IndicatorSupport.nanArray(5);
        double[] barsDown = IndicatorSupport.nanArray(5), barsUp = IndicatorSupport.nanArray(5);
        double[] distLow = IndicatorSupport.nanArray(5), distHigh = IndicatorSupport.nanArray(5);

        PriceActionService.calculateFractals(high, low, close, down, up, barsDown, barsUp, distLow, distHigh);

        assertTrue(Double.isNaN(down[3]));
        assertEquals(1.0, down[4]);
        assertEquals(2.0, barsDown[4]);
        assertFalse(Double.isNaN(distLow[4]));
    }
}
