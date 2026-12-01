package rgt.kraqus.calc;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.exists;
import static com.mongodb.client.model.Filters.or;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;
import org.bson.conversions.Bson;
import rgt.kraqus.MyConfig;

/**
 * Calculates and stores candle volume indicators: On-Balance Volume (OBV), the
 * Accumulation/Distribution Line, the 14-candle Money Flow Index (MFI), and
 * 20-candle Chaikin Money Flow (CMF).
 */
@ApplicationScoped
public class VolumeService {

    private static final String FLAG = "volumeIndicators.calcVolume";
    private static final String LEGACY_FLAG = "volumeIndicators.calculated";

    @Inject
    MyConfig config;

    /**
     * Calculates volume indicators from chronological candle history and saves them for
     * candles not already marked as calculated. Returns early if no work is pending.
     * Unavailable indicator values are stored as {@code null}.
     */
    public void calculateVolume() {
        Bson pending = or(eq(FLAG, false), and(exists(FLAG, false), eq(LEGACY_FLAG, false)));
        if (config.getCandleColl().find(and(eq("calcCandle", true), pending)).first() == null) {
            return;
        }
        List<CandleDTO> candles = IndicatorSupport.history(config);
        int n = candles.size();
        double[] high = IndicatorSupport.values(candles, IndicatorSupport.Value.HIGH);
        double[] low = IndicatorSupport.values(candles, IndicatorSupport.Value.LOW);
        double[] close = IndicatorSupport.values(candles, IndicatorSupport.Value.CLOSE);
        double[] volume = IndicatorSupport.values(candles, IndicatorSupport.Value.VOLUME);
        double[] typicalPrice = typicalPrice(high, low, close);
        double[] obv = obv(close, volume);
        double[] adLine = adLine(high, low, close, volume);
        double[] mfi = mfi(typicalPrice, volume, 14);
        double[] cmf = cmf(high, low, close, volume, 20);

        for (int i = 0; i < n; i++) {
            CandleDTO candle = candles.get(i);
            VolumeDTO dto = candle.getVolumeIndicators();
            if (dto == null || dto.isCalcVolume()) continue;
            dto.setObv(IndicatorSupport.decimal(obv[i]));
            dto.setAdLine(IndicatorSupport.decimal(adLine[i]));
            dto.setMfi14(IndicatorSupport.decimal(mfi[i]));
            dto.setCmf20(IndicatorSupport.decimal(cmf[i]));
            dto.setCalcVolume(true);
            config.getCandleColl().replaceOne(eq("_id", candle.getId()), candle);
        }
    }

    /**
     * Calculates the mean of each candle's high, low, and close.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @return the typical price series, with {@link Double#NaN} for unavailable prices
     */
    private static double[] typicalPrice(double[] high, double[] low, double[] close) {
        double[] out = IndicatorSupport.nanArray(close.length);
        for (int i = 0; i < close.length; i++) {
            if (IndicatorSupport.valid(high[i]) && IndicatorSupport.valid(low[i]) && IndicatorSupport.valid(close[i])) {
                out[i] = (high[i] + low[i] + close[i]) / 3.0;
            }
        }
        return out;
    }

    /**
     * Starts On-Balance Volume at zero and adds or subtracts volume when the close
     * rises or falls, respectively. An unchanged close leaves the running total unchanged.
     *
     * @param close the chronological closing prices
     * @param volume the volume aligned with {@code close}
     * @return the OBV series, with {@link Double#NaN} from the first missing input onward
     */
    private static double[] obv(double[] close, double[] volume) {
        double[] out = IndicatorSupport.nanArray(close.length);
        if (close.length > 0 && IndicatorSupport.valid(close[0]) && IndicatorSupport.valid(volume[0])) out[0] = 0;
        for (int i = 1; i < close.length; i++) {
            if (!IndicatorSupport.valid(close[i]) || !IndicatorSupport.valid(close[i - 1])
                    || !IndicatorSupport.valid(volume[i]) || !IndicatorSupport.valid(out[i - 1])) continue;
            out[i] = out[i - 1] + (close[i] > close[i - 1] ? volume[i]
                    : close[i] < close[i - 1] ? -volume[i] : 0);
        }
        return out;
    }

    /**
     * Accumulates volume weighted by the close's position in the high-low range.
     * Flat ranges contribute zero, and missing candles do not change the running total.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param volume the volume aligned with {@code close}
     * @return the Accumulation/Distribution series, with {@link Double#NaN} at missing inputs
     */
    private static double[] adLine(double[] high, double[] low, double[] close, double[] volume) {
        double[] out = IndicatorSupport.nanArray(close.length);
        double running = 0;
        for (int i = 0; i < close.length; i++) {
            if (!IndicatorSupport.valid(high[i]) || !IndicatorSupport.valid(low[i])
                    || !IndicatorSupport.valid(close[i]) || !IndicatorSupport.valid(volume[i])) continue;
            double range = high[i] - low[i];
            double moneyFlowVolume = range != 0
                    ? (((close[i] - low[i]) - (high[i] - close[i])) / range) * volume[i] : 0;
            running += moneyFlowVolume;
            out[i] = running;
        }
        return out;
    }

    /**
     * Compares rolling positive and negative money flow based on changes in typical price.
     * Missing inputs contribute no flow, and a window with zero negative flow returns 100.
     *
     * @param typicalPrice the chronological typical prices
     * @param volume the volume aligned with {@code typicalPrice}
     * @param period the number of candles in the look-back window
     * @return the Money Flow Index series, with {@link Double#NaN} during warm-up
     */
    private static double[] mfi(double[] typicalPrice, double[] volume, int period) {
        double[] out = IndicatorSupport.nanArray(typicalPrice.length);
        double[] positive = new double[typicalPrice.length], negative = new double[typicalPrice.length];
        for (int i = 1; i < typicalPrice.length; i++) {
            if (!IndicatorSupport.valid(typicalPrice[i]) || !IndicatorSupport.valid(typicalPrice[i - 1])
                    || !IndicatorSupport.valid(volume[i])) continue;
            double rawMoneyFlow = typicalPrice[i] * volume[i];
            if (typicalPrice[i] > typicalPrice[i - 1]) positive[i] = rawMoneyFlow;
            else if (typicalPrice[i] < typicalPrice[i - 1]) negative[i] = rawMoneyFlow;
        }
        for (int i = period; i < typicalPrice.length; i++) {
            double positiveSum = 0, negativeSum = 0;
            for (int j = i - period + 1; j <= i; j++) {
                positiveSum += positive[j]; negativeSum += negative[j];
            }
            out[i] = negativeSum == 0 ? 100 : 100 - 100 / (1 + positiveSum / negativeSum);
        }
        return out;
    }

    /**
     * Divides summed money flow volume by summed volume over each complete window.
     * A valid window with zero total volume returns zero.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param volume the volume aligned with {@code close}
     * @param period the number of candles in the look-back window
     * @return the Chaikin Money Flow series, with {@link Double#NaN} for incomplete or invalid windows
     */
    private static double[] cmf(double[] high, double[] low, double[] close, double[] volume, int period) {
        double[] out = IndicatorSupport.nanArray(close.length), moneyFlowVolume = IndicatorSupport.nanArray(close.length);
        for (int i = 0; i < close.length; i++) {
            if (!IndicatorSupport.valid(high[i]) || !IndicatorSupport.valid(low[i])
                    || !IndicatorSupport.valid(close[i]) || !IndicatorSupport.valid(volume[i])) continue;
            double range = high[i] - low[i];
            moneyFlowVolume[i] = range != 0
                    ? (((close[i] - low[i]) - (high[i] - close[i])) / range) * volume[i] : 0;
        }
        for (int i = period - 1; i < close.length; i++) {
            double flowSum = 0, volumeSum = 0;
            boolean valid = true;
            for (int j = i - period + 1; j <= i; j++) {
                if (!IndicatorSupport.valid(moneyFlowVolume[j]) || !IndicatorSupport.valid(volume[j])) { valid = false; break; }
                flowSum += moneyFlowVolume[j]; volumeSum += volume[j];
            }
            if (valid) out[i] = volumeSum != 0 ? flowSum / volumeSum : 0;
        }
        return out;
    }
}
