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
 * Calculates and stores price-action indicators: confirmed swing highs and lows,
 * candlestick patterns, and the close's position within Bollinger and Donchian channels.
 */
@ApplicationScoped
public class PriceActionService {

    private static final String FLAG = "priceActionIndicators.calcPriceAction";
    private static final String LEGACY_FLAG = "priceActionIndicators.calculated";

    @Inject
    MyConfig config;

    /**
     * Calculates price-action indicators from chronological candle history and saves them
     * for candles not already marked as calculated. Returns early if no work is pending.
     * Unavailable indicator values are stored as {@code null}.
     */
    public void calculatePriceAction() {
        Bson pending = or(eq(FLAG, false), and(exists(FLAG, false), eq(LEGACY_FLAG, false)));
        if (config.getCandleColl().find(and(eq("calcCandle", true), pending)).first() == null) {
            return;
        }
        List<CandleDTO> candles = IndicatorSupport.history(config);
        int n = candles.size();
        double[] open = IndicatorSupport.values(candles, IndicatorSupport.Value.OPEN);
        double[] high = IndicatorSupport.values(candles, IndicatorSupport.Value.HIGH);
        double[] low = IndicatorSupport.values(candles, IndicatorSupport.Value.LOW);
        double[] close = IndicatorSupport.values(candles, IndicatorSupport.Value.CLOSE);
        double[] bollingerUpper = IndicatorSupport.values(candles, IndicatorSupport.Value.BOLLINGER_UPPER);
        double[] bollingerLower = IndicatorSupport.values(candles, IndicatorSupport.Value.BOLLINGER_LOWER);

        double[] fractalDown = IndicatorSupport.nanArray(n), fractalUp = IndicatorSupport.nanArray(n);
        double[] barsDown = IndicatorSupport.nanArray(n), barsUp = IndicatorSupport.nanArray(n);
        double[] distLow = IndicatorSupport.nanArray(n), distHigh = IndicatorSupport.nanArray(n);
        calculateFractals(high, low, close, fractalDown, fractalUp, barsDown, barsUp, distLow, distHigh);
        double[] hammer = IndicatorSupport.nanArray(n), shootingStar = IndicatorSupport.nanArray(n);
        double[] bullishEngulfing = IndicatorSupport.nanArray(n), bearishEngulfing = IndicatorSupport.nanArray(n);
        double[] doji = IndicatorSupport.nanArray(n);
        calculateCandles(open, high, low, close, hammer, shootingStar, bullishEngulfing, bearishEngulfing, doji);
        double[] bollingerPctB = bollingerPctB(close, bollingerUpper, bollingerLower);
        double[] donchianPctB20 = donchianPctB(high, low, close, 20);

        for (int i = 0; i < n; i++) {
            CandleDTO candle = candles.get(i);
            PriceActionDTO dto = candle.getPriceActionIndicators();
            if (dto == null || dto.isCalcPriceAction()) continue;
            dto.setFractalDown(IndicatorSupport.bool(fractalDown[i]));
            dto.setFractalUp(IndicatorSupport.bool(fractalUp[i]));
            dto.setBarsSinceFractalDown(IndicatorSupport.integer(barsDown[i]));
            dto.setBarsSinceFractalUp(IndicatorSupport.integer(barsUp[i]));
            dto.setDistSwingLow(IndicatorSupport.decimal(distLow[i]));
            dto.setDistSwingHigh(IndicatorSupport.decimal(distHigh[i]));
            dto.setBullHammer(IndicatorSupport.bool(hammer[i]));
            dto.setBearShootingStar(IndicatorSupport.bool(shootingStar[i]));
            dto.setBullEngulfing(IndicatorSupport.bool(bullishEngulfing[i]));
            dto.setBearEngulfing(IndicatorSupport.bool(bearishEngulfing[i]));
            dto.setDoji(IndicatorSupport.bool(doji[i]));
            dto.setBollingerPctB(IndicatorSupport.decimal(bollingerPctB[i]));
            dto.setDonchianPctB20(IndicatorSupport.decimal(donchianPctB20[i]));
            dto.setCalcPriceAction(true);
            config.getCandleColl().replaceOne(eq("_id", candle.getId()), candle);
        }
    }

    /**
     * Confirms swings using a five-candle window. Each fractal flag is written two candles
     * after the swing, but bars since the swing are counted from its original candle.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param down the output for confirmed swing-low flags (1 or 0)
     * @param up the output for confirmed swing-high flags (1 or 0)
     * @param barsDown the output for candles since the last confirmed swing low
     * @param barsUp the output for candles since the last confirmed swing high
     * @param distLow the output for the close minus the last confirmed swing low
     * @param distHigh the output for the last confirmed swing high minus the close
     */
    static void calculateFractals(double[] high, double[] low, double[] close,
            double[] down, double[] up, double[] barsDown, double[] barsUp,
            double[] distLow, double[] distHigh) {
        double lastLowPrice = Double.NaN, lastHighPrice = Double.NaN;
        int lastLowBar = -1, lastHighBar = -1;
        for (int i = 0; i < close.length; i++) {
            if (i >= 4) {
                int center = i - 2;
                boolean isDown = true, isUp = true;
                for (int j = i - 4; j <= i; j++) {
                    if (!IndicatorSupport.valid(low[center]) || !IndicatorSupport.valid(low[j])
                            || !IndicatorSupport.valid(high[center]) || !IndicatorSupport.valid(high[j])) {
                        isDown = false; isUp = false; break;
                    }
                    if (low[center] > low[j]) isDown = false;
                    if (high[center] < high[j]) isUp = false;
                }
                down[i] = isDown ? 1 : 0;
                up[i] = isUp ? 1 : 0;
                if (isDown) { lastLowPrice = low[center]; lastLowBar = center; }
                if (isUp) { lastHighPrice = high[center]; lastHighBar = center; }
            }
            if (lastLowBar >= 0) { barsDown[i] = i - lastLowBar; distLow[i] = close[i] - lastLowPrice; }
            if (lastHighBar >= 0) { barsUp[i] = i - lastHighBar; distHigh[i] = lastHighPrice - close[i]; }
        }
    }

    /**
     * Writes candlestick pattern flags as 1 for a match or 0 otherwise.
     * Entries without the required price data are left unchanged.
     *
     * @param open the chronological opening prices
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param hammer the output for hammer flags
     * @param shootingStar the output for shooting-star flags
     * @param bullishEngulfing the output for bullish engulfing flags
     * @param bearishEngulfing the output for bearish engulfing flags
     * @param doji the output for doji flags
     */
    private static void calculateCandles(double[] open, double[] high, double[] low, double[] close,
            double[] hammer, double[] shootingStar, double[] bullishEngulfing,
            double[] bearishEngulfing, double[] doji) {
        for (int i = 0; i < close.length; i++) {
            if (!IndicatorSupport.valid(open[i]) || !IndicatorSupport.valid(high[i])
                    || !IndicatorSupport.valid(low[i]) || !IndicatorSupport.valid(close[i])) continue;
            double body = Math.abs(close[i] - open[i]);
            double range = high[i] - low[i];
            double upperShadow = high[i] - Math.max(close[i], open[i]);
            double lowerShadow = Math.min(close[i], open[i]) - low[i];
            hammer[i] = lowerShadow >= 2 * body && upperShadow <= 0.25 * body ? 1 : 0;
            shootingStar[i] = upperShadow >= 2 * body && lowerShadow <= 0.25 * body ? 1 : 0;
            doji[i] = range > 0 && body <= 0.1 * range ? 1 : 0;
            if (i > 0 && IndicatorSupport.valid(open[i - 1]) && IndicatorSupport.valid(close[i - 1])) {
                bullishEngulfing[i] = close[i] > open[i] && close[i - 1] < open[i - 1]
                        && close[i] >= open[i - 1] && open[i] <= close[i - 1] ? 1 : 0;
                bearishEngulfing[i] = close[i] < open[i] && close[i - 1] > open[i - 1]
                        && open[i] >= close[i - 1] && close[i] <= open[i - 1] ? 1 : 0;
            }
        }
    }

    /**
     * Measures the close relative to the Bollinger Bands, where 0 is the lower band
     * and 1 is the upper band. Values outside the bands are not clipped.
     *
     * @param close the chronological closing prices
     * @param upper the upper band values aligned with {@code close}
     * @param lower the lower band values aligned with {@code close}
     * @return the %B series, with {@link Double#NaN} for flat bands or unavailable values
     */
    private static double[] bollingerPctB(double[] close, double[] upper, double[] lower) {
        double[] out = IndicatorSupport.nanArray(close.length);
        for (int i = 0; i < close.length; i++) {
            double width = upper[i] - lower[i];
            if (IndicatorSupport.valid(width) && width != 0 && IndicatorSupport.valid(close[i])) {
                out[i] = (close[i] - lower[i]) / width;
            }
        }
        return out;
    }

    /**
     * Measures the close relative to the rolling high-low range, including the current candle.
     *
     * @param high the chronological highs
     * @param low the chronological lows
     * @param close the chronological closing prices
     * @param period the number of candles in the look-back window
     * @return the channel position series, with 0.5 for flat ranges and
     *         {@link Double#NaN} for warm-up or unavailable values
     */
    private static double[] donchianPctB(double[] high, double[] low, double[] close, int period) {
        double[] out = IndicatorSupport.nanArray(close.length);
        for (int i = period - 1; i < close.length; i++) {
            double hh = -Double.MAX_VALUE, ll = Double.MAX_VALUE;
            boolean valid = IndicatorSupport.valid(close[i]);
            for (int j = i - period + 1; j <= i; j++) {
                if (!IndicatorSupport.valid(high[j]) || !IndicatorSupport.valid(low[j])) { valid = false; break; }
                hh = Math.max(hh, high[j]); ll = Math.min(ll, low[j]);
            }
            if (valid) out[i] = hh - ll != 0 ? (close[i] - ll) / (hh - ll) : 0.5;
        }
        return out;
    }
}
