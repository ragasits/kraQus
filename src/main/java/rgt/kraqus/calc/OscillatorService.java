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
 * Calculates and stores stochastic %K (14 candles), stochastic %D (a 3-candle
 * average of %K), StochRSI (14 candles), and Williams %R (14 candles).
 */
@ApplicationScoped
public class OscillatorService {

    private static final String FLAG = "oscillatorIndicators.calcOscillator";
    private static final String LEGACY_FLAG = "oscillatorIndicators.calculated";

    @Inject
    MyConfig config;

    /**
     * Updates candles whose oscillator values have not been calculated.
     * Uses chronological candle history and stores unavailable values as {@code null},
     * including during warm-up. Returns without loading history if no work is pending.
     */
    public void calculateOscillator() {
        Bson pending = or(eq(FLAG, false), and(exists(FLAG, false), eq(LEGACY_FLAG, false)));
        if (config.getCandleColl().find(and(eq("calcCandle", true), pending)).first() == null) {
            return;
        }
        List<CandleDTO> candles = IndicatorSupport.history(config);
        int n = candles.size();
        double[] high = IndicatorSupport.values(candles, IndicatorSupport.Value.HIGH);
        double[] low = IndicatorSupport.values(candles, IndicatorSupport.Value.LOW);
        double[] close = IndicatorSupport.values(candles, IndicatorSupport.Value.CLOSE);
        double[] rsi = IndicatorSupport.values(candles, IndicatorSupport.Value.RSI);
        double[] k = stochasticK(high, low, close, 14);
        double[] d = sma(k, 3);
        double[] stochRsi = stochasticRsi(rsi, 14);
        double[] williamsR = williamsR(high, low, close, 14);

        for (int i = 0; i < n; i++) {
            CandleDTO candle = candles.get(i);
            OscillatorDTO dto = candle.getOscillatorIndicators();
            if (dto == null || dto.isCalcOscillator()) continue;
            dto.setStochK14(IndicatorSupport.decimal(k[i]));
            dto.setStochD14(IndicatorSupport.decimal(d[i]));
            dto.setStochRSI14(IndicatorSupport.decimal(stochRsi[i]));
            dto.setWilliamsR14(IndicatorSupport.decimal(williamsR[i]));
            dto.setCalcOscillator(true);
            config.getCandleColl().replaceOne(eq("_id", candle.getId()), candle);
        }
    }

    /**
     * Measures each close's position in the rolling high-low range as a percentage.
     *
     * @param high the highs in chronological order
     * @param low the lows aligned with {@code high}
     * @param close the closing prices aligned with {@code high}
     * @param period the number of candles in the look-back window
     * @return the %K series, with 50 for flat ranges and {@link Double#NaN} for unavailable values
     */
    static double[] stochasticK(double[] high, double[] low, double[] close, int period) {
        double[] out = IndicatorSupport.nanArray(close.length);
        for (int i = period - 1; i < close.length; i++) {
            double hh = -Double.MAX_VALUE, ll = Double.MAX_VALUE;
            boolean valid = IndicatorSupport.valid(close[i]);
            for (int j = i - period + 1; j <= i; j++) {
                if (!IndicatorSupport.valid(high[j]) || !IndicatorSupport.valid(low[j])) { valid = false; break; }
                hh = Math.max(hh, high[j]); ll = Math.min(ll, low[j]);
            }
            if (valid) out[i] = hh - ll != 0 ? 100 * (close[i] - ll) / (hh - ll) : 50;
        }
        return out;
    }

    /**
     * Computes a simple moving average using only complete windows of finite values.
     *
     * @param values the chronological input series
     * @param period the number of values to average
     * @return the moving average series, with {@link Double#NaN} for unavailable values
     */
    private static double[] sma(double[] values, int period) {
        double[] out = IndicatorSupport.nanArray(values.length);
        for (int i = period - 1; i < values.length; i++) {
            double sum = 0; boolean valid = true;
            for (int j = i - period + 1; j <= i; j++) {
                if (!IndicatorSupport.valid(values[j])) { valid = false; break; }
                sum += values[j];
            }
            if (valid) out[i] = sum / period;
        }
        return out;
    }

    /**
     * Normalizes each RSI value against the minimum and maximum RSI in its look-back window.
     *
     * @param rsi the chronological RSI series
     * @param period the number of values in the look-back window
     * @return the StochRSI series on a 0–1 scale, with 0 for flat ranges and
     *         {@link Double#NaN} for unavailable values
     */
    static double[] stochasticRsi(double[] rsi, int period) {
        double[] out = IndicatorSupport.nanArray(rsi.length);
        for (int i = period - 1; i < rsi.length; i++) {
            double max = -Double.MAX_VALUE, min = Double.MAX_VALUE;
            boolean valid = true;
            for (int j = i - period + 1; j <= i; j++) {
                if (!IndicatorSupport.valid(rsi[j])) { valid = false; break; }
                max = Math.max(max, rsi[j]); min = Math.min(min, rsi[j]);
            }
            if (valid) out[i] = max - min != 0 ? (rsi[i] - min) / (max - min) : 0;
        }
        return out;
    }

    /**
     * Measures how far the close is below the rolling high relative to the high-low range.
     *
     * @param high the highs in chronological order
     * @param low the lows aligned with {@code high}
     * @param close the closing prices aligned with {@code high}
     * @param period the number of candles in the look-back window
     * @return the Williams %R series, with -50 for flat ranges and {@link Double#NaN} for unavailable values
     */
    private static double[] williamsR(double[] high, double[] low, double[] close, int period) {
        double[] out = IndicatorSupport.nanArray(close.length);
        for (int i = period - 1; i < close.length; i++) {
            double hh = -Double.MAX_VALUE, ll = Double.MAX_VALUE;
            boolean valid = IndicatorSupport.valid(close[i]);
            for (int j = i - period + 1; j <= i; j++) {
                if (!IndicatorSupport.valid(high[j]) || !IndicatorSupport.valid(low[j])) { valid = false; break; }
                hh = Math.max(hh, high[j]); ll = Math.min(ll, low[j]);
            }
            if (valid) out[i] = hh - ll != 0 ? -100 * (hh - close[i]) / (hh - ll) : -50;
        }
        return out;
    }
}
