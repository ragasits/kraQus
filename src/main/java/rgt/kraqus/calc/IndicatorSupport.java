package rgt.kraqus.calc;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import com.mongodb.client.model.Sorts;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import rgt.kraqus.MyConfig;

/**
 * Shared helpers for grouped indicator calculations.
 * Queries MongoDB for pending work and chronological candle history, and converts
 * between candle values and numeric series that use {@link Double#NaN} for missing data.
 */
final class IndicatorSupport {

    private IndicatorSupport() {
    }

    /**
     * Checks for a calculated candle whose indicator flag is explicitly {@code false}.
     *
     * @param config the configuration providing the candle collection
     * @param flagPath the MongoDB field path of the indicator flag
     * @return {@code true} if at least one matching candle exists
     */
    static boolean hasPending(MyConfig config, String flagPath) {
        return config.getCandleColl()
                .find(and(eq("calcCandle", true), eq(flagPath, false)))
                .first() != null;
    }

    /**
     * Loads all candles marked as calculated, ordered by ascending start date.
     *
     * @param config the configuration providing the candle collection
     * @return the calculated candles in chronological order
     */
    static List<CandleDTO> history(MyConfig config) {
        return config.getCandleColl()
                .find(eq("calcCandle", true))
                .sort(Sorts.ascending("startDate"))
                .into(new ArrayList<>());
    }

    /**
     * Extracts a numeric series in the same order as the input candles.
     *
     * @param candles the candles to read
     * @param value the candle or indicator field to extract
     * @return one value per candle, using {@link Double#NaN} when the field has no value
     */
    static double[] values(List<CandleDTO> candles, Value value) {
        double[] out = new double[candles.size()];
        Arrays.fill(out, Double.NaN);
        for (int i = 0; i < out.length; i++) {
            CandleDTO candle = candles.get(i);
            BigDecimal number = switch (value) {
                case OPEN -> candle.getOpen();
                case HIGH -> candle.getHigh();
                case LOW -> candle.getLow();
                case CLOSE -> candle.getClose();
                case VOLUME -> candle.getVolume();
                case RSI -> candle.getRsi() == null ? null : candle.getRsi().getRsi();
                case MACD_HISTOGRAM -> candle.getMacd() == null ? null : candle.getMacd().getMacdHistogram();
                case BOLLINGER_UPPER -> candle.getBollinger() == null ? null : candle.getBollinger().getBollingerUpper();
                case BOLLINGER_LOWER -> candle.getBollinger() == null ? null : candle.getBollinger().getBollingerLower();
            };
            if (number != null) out[i] = number.doubleValue();
        }
        return out;
    }

    /**
     * Creates an array filled with {@link Double#NaN}.
     *
     * @param size the length of the array
     * @return the new array
     */
    static double[] nanArray(int size) {
        double[] out = new double[size];
        Arrays.fill(out, Double.NaN);
        return out;
    }

    /**
     * Converts a finite series value to a decimal.
     *
     * @param value the series value
     * @return the decimal representation, or {@code null} if the value is not finite
     */
    static BigDecimal decimal(double value) {
        return Double.isFinite(value) ? BigDecimal.valueOf(value) : null;
    }

    /**
     * Interprets a finite series value as a boolean.
     *
     * @param value the series value
     * @return {@code false} for zero, {@code true} for finite nonzero values, or
     *         {@code null} if the value is not finite
     */
    static Boolean bool(double value) {
        return Double.isFinite(value) ? value != 0.0 : null;
    }

    /**
     * Converts a finite series value to an integer using a Java cast.
     *
     * @param value the series value
     * @return the value cast to {@code int}, or {@code null} if the value is not finite
     */
    static Integer integer(double value) {
        return Double.isFinite(value) ? (int) value : null;
    }

    /**
     * Tests whether a series value is finite.
     *
     * @param value the series value
     * @return {@code true} if the value is neither NaN nor infinite
     */
    static boolean valid(double value) {
        return Double.isFinite(value);
    }

    enum Value {
        OPEN, HIGH, LOW, CLOSE, VOLUME, RSI, MACD_HISTOGRAM, BOLLINGER_UPPER, BOLLINGER_LOWER
    }
}
