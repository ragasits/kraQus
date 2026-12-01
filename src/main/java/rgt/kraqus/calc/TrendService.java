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
 * Calculates and stores candle trend indicators: average true range (ATR),
 * directional movement and ADX, Parabolic SAR, rate of change, and divergence
 * between price changes and changes in RSI or the MACD histogram.
 */
@ApplicationScoped
public class TrendService {

    private static final int ATR_PERIOD = 14;
    private static final int DMI_PERIOD = 14;
    private static final String FLAG = "trendIndicators.calcTrend";
    private static final String LEGACY_FLAG = "trendIndicators.calculated";

    @Inject
    MyConfig config;

    /**
     * Counts candles whose trend indicators are marked as calculated.
     *
     * @return the number of candles with {@code trendIndicators.calcTrend} set to {@code true},
     *         falling back to {@code trendIndicators.calculated} when the new field is absent
     */
    public long countCalculatedTrend() {
        return config.getCandleColl().countDocuments(trendFlagEquals(true));
    }

    /**
     * Builds a filter that prefers the current trend flag over the legacy flag.
     *
     * @param value the calculation status to match
     * @return a MongoDB filter matching the requested status
     */
    private static Bson trendFlagEquals(boolean value) {
        return or(eq(FLAG, value), and(exists(FLAG, false), eq(LEGACY_FLAG, value)));
    }

    /**
     * Calculates trend indicators using chronological candle history and saves them for
     * candles not already marked as calculated. Returns early if no work is pending.
     * Unavailable indicator values are stored as {@code null}.
     */
    public void calculateTrend() {
        if (config.getCandleColl().find(and(eq("calcCandle", true), trendFlagEquals(false))).first() == null) {
            return;
        }
        List<CandleDTO> candles = IndicatorSupport.history(config);
        int n = candles.size();
        double[] high = IndicatorSupport.values(candles, IndicatorSupport.Value.HIGH);
        double[] low = IndicatorSupport.values(candles, IndicatorSupport.Value.LOW);
        double[] close = IndicatorSupport.values(candles, IndicatorSupport.Value.CLOSE);
        double[] rsi = IndicatorSupport.values(candles, IndicatorSupport.Value.RSI);
        double[] macd = IndicatorSupport.values(candles, IndicatorSupport.Value.MACD_HISTOGRAM);

        double[] atr = IndicatorSupport.nanArray(n);
        calculateAtr(high, low, close, ATR_PERIOD, atr);
        double[][] dmi14 = dmi(high, low, close, DMI_PERIOD);
        double[] adx28 = dmi(high, low, close, 28)[2];
        double[] adxFalling = IndicatorSupport.nanArray(n);
        double[] priceSlope = slope(close, 14);
        double[] rsiSlope = slope(rsi, 14);
        double[] macdSlope = slope(macd, 14);
        double[] bullDiv = IndicatorSupport.nanArray(n), bearDiv = IndicatorSupport.nanArray(n);
        double[] macdBullDiv = IndicatorSupport.nanArray(n), macdBearDiv = IndicatorSupport.nanArray(n);
        for (int i = 1; i < n; i++) {
            if (IndicatorSupport.valid(dmi14[2][i]) && IndicatorSupport.valid(dmi14[2][i - 1])) {
                adxFalling[i] = dmi14[2][i] < dmi14[2][i - 1] ? 1 : 0;
            }
        }
        for (int i = 0; i < n; i++) {
            if (IndicatorSupport.valid(priceSlope[i]) && IndicatorSupport.valid(rsiSlope[i])) {
                bullDiv[i] = priceSlope[i] < 0 && rsiSlope[i] > 0 ? 1 : 0;
                bearDiv[i] = priceSlope[i] > 0 && rsiSlope[i] < 0 ? 1 : 0;
            }
            if (IndicatorSupport.valid(priceSlope[i]) && IndicatorSupport.valid(macdSlope[i])) {
                macdBullDiv[i] = priceSlope[i] < 0 && macdSlope[i] > 0 ? 1 : 0;
                macdBearDiv[i] = priceSlope[i] > 0 && macdSlope[i] < 0 ? 1 : 0;
            }
        }
        double[] psar = IndicatorSupport.nanArray(n);
        calculatePsar(high, low, 0.02, 0.02, 0.2, psar);
        double[] psarBull = IndicatorSupport.nanArray(n), psarFlip = IndicatorSupport.nanArray(n);
        for (int i = 0; i < n; i++) {
            if (IndicatorSupport.valid(psar[i]) && IndicatorSupport.valid(close[i])) {
                psarBull[i] = close[i] > psar[i] ? 1 : 0;
            }
            if (i > 0 && IndicatorSupport.valid(psarBull[i]) && IndicatorSupport.valid(psarBull[i - 1])) {
                psarFlip[i] = psarBull[i] != psarBull[i - 1] ? 1 : 0;
            }
        }
        double[] roc5 = roc(close, 5), roc10 = roc(close, 10), roc20 = roc(close, 20);

        for (int i = 0; i < n; i++) {
            CandleDTO candle = candles.get(i);
            TrendDTO d = candle.getTrendIndicators();
            if (d == null || d.isCalcTrend()) {
                continue;
            }
            d.setAtr14(IndicatorSupport.decimal(atr[i]));
            d.setPlusDI14(IndicatorSupport.decimal(dmi14[0][i]));
            d.setMinusDI14(IndicatorSupport.decimal(dmi14[1][i]));
            d.setAdx14(IndicatorSupport.decimal(dmi14[2][i]));
            d.setAdx28(IndicatorSupport.decimal(adx28[i]));
            d.setAdxFalling(IndicatorSupport.bool(adxFalling[i]));
            d.setPriceSlope14(IndicatorSupport.decimal(priceSlope[i]));
            d.setRsiSlope14(IndicatorSupport.decimal(rsiSlope[i]));
            d.setMacdHistSlope14(IndicatorSupport.decimal(macdSlope[i]));
            d.setBullDiv(IndicatorSupport.bool(bullDiv[i]));
            d.setBearDiv(IndicatorSupport.bool(bearDiv[i]));
            d.setMacdBullDiv(IndicatorSupport.bool(macdBullDiv[i]));
            d.setMacdBearDiv(IndicatorSupport.bool(macdBearDiv[i]));
            d.setPsar(IndicatorSupport.decimal(psar[i]));
            d.setPsarBull(IndicatorSupport.bool(psarBull[i]));
            d.setPsarFlip(IndicatorSupport.bool(psarFlip[i]));
            d.setRoc5(IndicatorSupport.decimal(roc5[i]));
            d.setRoc10(IndicatorSupport.decimal(roc10[i]));
            d.setRoc20(IndicatorSupport.decimal(roc20[i]));
            d.setCalcTrend(true);
            config.getCandleColl().replaceOne(eq("_id", candle.getId()), candle);
        }
    }

    /**
     * Computes average true range using an initial simple average followed by Wilder smoothing.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param period the number of candles in the smoothing period
     * @param out the output series, prefilled with {@link Double#NaN} for unavailable values
     */
    static void calculateAtr(double[] high, double[] low, double[] close, int period, double[] out) {
        double[] tr = IndicatorSupport.nanArray(high.length);
        for (int i = 0; i < high.length; i++) {
            if (!IndicatorSupport.valid(high[i]) || !IndicatorSupport.valid(low[i])) {
                continue;
            }
            if (i == 0) {
                tr[i] = high[i] - low[i];
            } else if (IndicatorSupport.valid(close[i - 1])) {
                tr[i] = Math.max(high[i] - low[i], Math.max(Math.abs(high[i] - close[i - 1]), Math.abs(low[i] - close[i - 1])));
            }
        }
        if (high.length < period) {
            return;
        }
        double sum = 0;
        for (int i = 0; i < period; i++) {
            if (!IndicatorSupport.valid(tr[i])) {
                return;
            }
            sum += tr[i];
        }
        out[period - 1] = sum / period;
        for (int i = period; i < high.length; i++) {
            if (IndicatorSupport.valid(tr[i]) && IndicatorSupport.valid(out[i - 1])) {
                out[i] = (out[i - 1] * (period - 1) + tr[i]) / period;
            }
        }
    }

    /**
     * Computes the directional indicators and average directional index (ADX).
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param period the number of candles in the smoothing period
     * @return the +DI, -DI, and ADX series, in that order, with warm-up entries set to {@link Double#NaN}
     */
    static double[][] dmi(double[] high, double[] low, double[] close, int period) {
        int n = high.length;
        double[] tr = new double[n], plusDm = new double[n], minusDm = new double[n];
        for (int i = 1; i < n; i++) {
            if (!validCandle(high, low, close, i)) {
                tr[i] = plusDm[i] = minusDm[i] = Double.NaN;
                continue;
            }
            double up = high[i] - high[i - 1], down = low[i - 1] - low[i];
            plusDm[i] = up > down && up > 0 ? up : 0;
            minusDm[i] = down > up && down > 0 ? down : 0;
            tr[i] = Math.max(high[i] - low[i], Math.max(Math.abs(high[i] - close[i - 1]), Math.abs(low[i] - close[i - 1])));
        }
        double[] pdi = IndicatorSupport.nanArray(n), mdi = IndicatorSupport.nanArray(n), dx = new double[n];
        double[] adx = IndicatorSupport.nanArray(n);
        if (n > period) {
            double smoothTr = 0, smoothPlus = 0, smoothMinus = 0;
            for (int i = 1; i <= period; i++) {
                if (!IndicatorSupport.valid(tr[i])) {
                    return new double[][]{pdi, mdi, adx};
                }
                smoothTr += tr[i];
                smoothPlus += plusDm[i];
                smoothMinus += minusDm[i];
            }
            double[] smoothTrs = new double[n], smoothPluses = new double[n], smoothMinuses = new double[n];
            smoothTrs[period] = smoothTr;
            smoothPluses[period] = smoothPlus;
            smoothMinuses[period] = smoothMinus;
            for (int i = period + 1; i < n; i++) {
                if (!IndicatorSupport.valid(tr[i])) {
                    continue;
                }
                smoothTrs[i] = smoothTrs[i - 1] - smoothTrs[i - 1] / period + tr[i];
                smoothPluses[i] = smoothPluses[i - 1] - smoothPluses[i - 1] / period + plusDm[i];
                smoothMinuses[i] = smoothMinuses[i - 1] - smoothMinuses[i - 1] / period + minusDm[i];
            }
            for (int i = period; i < n; i++) {
                if (smoothTrs[i] == 0) {
                    continue;
                }
                pdi[i] = 100 * smoothPluses[i] / smoothTrs[i];
                mdi[i] = 100 * smoothMinuses[i] / smoothTrs[i];
                double sum = pdi[i] + mdi[i];
                dx[i] = sum != 0 ? 100 * Math.abs(pdi[i] - mdi[i]) / sum : 0;
            }
            int start = 2 * period;
            if (n > start) {
                double sum = 0;
                for (int i = period + 1; i <= start; i++) {
                    sum += dx[i];
                }
                adx[start] = sum / period;
                for (int i = start + 1; i < n; i++) {
                    adx[i] = (adx[i - 1] * (period - 1) + dx[i]) / period;
                }
            }
        }
        return new double[][]{pdi, mdi, adx};
    }

    /**
     * Checks whether the prices needed for a directional movement step are finite.
     *
     * @param h the chronological highs
     * @param l the chronological lows
     * @param c the chronological closing prices
     * @param i the current candle index, greater than zero
     * @return {@code true} if both candles' highs and lows and the previous close are finite
     */
    private static boolean validCandle(double[] h, double[] l, double[] c, int i) {
        return IndicatorSupport.valid(h[i]) && IndicatorSupport.valid(l[i])
                && IndicatorSupport.valid(h[i - 1]) && IndicatorSupport.valid(l[i - 1])
                && IndicatorSupport.valid(c[i - 1]);
    }

    /**
     * Measures the difference between each value and the value a fixed number of candles earlier.
     *
     * @param values the chronological input series
     * @param period the number of candles to look back
     * @return the difference series, with {@link Double#NaN} where either value is unavailable
     */
    private static double[] slope(double[] values, int period) {
        double[] out = IndicatorSupport.nanArray(values.length);
        for (int i = period; i < values.length; i++) {
            if (IndicatorSupport.valid(values[i]) && IndicatorSupport.valid(values[i - period])) {
                out[i] = values[i] - values[i - period];
            }
        }
        return out;
    }

    /**
     * Measures the percentage change in close over a fixed look-back period.
     *
     * @param close the chronological closing prices
     * @param period the number of candles to look back
     * @return the rate-of-change series, with {@link Double#NaN} for missing values or a zero prior close
     */
    private static double[] roc(double[] close, int period) {
        double[] out = IndicatorSupport.nanArray(close.length);
        for (int i = period; i < close.length; i++) {
            if (IndicatorSupport.valid(close[i]) && IndicatorSupport.valid(close[i - period]) && close[i - period] != 0) {
                out[i] = 100 * (close[i] - close[i - period]) / close[i - period];
            }
        }
        return out;
    }

    /**
     * Computes Parabolic SAR, resetting the acceleration factor when the trend reverses.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param af0 the initial acceleration factor
     * @param afStep the increment applied when the trend reaches a new extreme
     * @param afMax the maximum acceleration factor
     * @param out the output series, prefilled with {@link Double#NaN} for unavailable values
     */
    private static void calculatePsar(double[] high, double[] low, double af0, double afStep, double afMax, double[] out) {
        int n = high.length;
        if (n < 2 || !IndicatorSupport.valid(high[0]) || !IndicatorSupport.valid(high[1])
                || !IndicatorSupport.valid(low[0]) || !IndicatorSupport.valid(low[1])) {
            return;
        }
        boolean up = high[1] >= high[0];
        double af = af0, ep = up ? high[0] : low[0], sar = up ? low[0] : high[0];
        for (int i = 1; i < n; i++) {
            if (!IndicatorSupport.valid(high[i]) || !IndicatorSupport.valid(low[i])) {
                continue;
            }
            double prior = sar;
            sar = prior + af * (ep - prior);
            if (up) {
                sar = Math.min(sar, low[i - 1]);
                if (i >= 2) {
                    sar = Math.min(sar, low[i - 2]);
                }
                if (high[i] > ep) {
                    ep = high[i];
                    af = Math.min(afMax, af + afStep);
                }
                if (low[i] < sar) {
                    up = false;
                    sar = ep;
                    ep = low[i];
                    af = af0;
                }
            } else {
                sar = Math.max(sar, high[i - 1]);
                if (i >= 2) {
                    sar = Math.max(sar, high[i - 2]);
                }
                if (low[i] < ep) {
                    ep = low[i];
                    af = Math.min(afMax, af + afStep);
                }
                if (high[i] > sar) {
                    up = true;
                    sar = ep;
                    ep = high[i];
                    af = af0;
                }
            }
            out[i] = sar;
        }
    }
}
