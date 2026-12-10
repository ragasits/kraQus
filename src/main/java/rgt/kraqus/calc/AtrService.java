package rgt.kraqus.calc;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.lte;
import static com.mongodb.client.model.Filters.ne;
import com.mongodb.client.model.Sorts;
import static com.mongodb.client.model.Updates.set;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import rgt.kraqus.MyConfig;

/**
 * Calculates standalone 14-candle Average True Range (ATR).
 */
@ApplicationScoped
public class AtrService {

    private static final int ATR_PERIOD = 14;
    private static final int ATR_SCALE = 2;
    private static final String FLAG = "atr.calcAtr";
    private static final String STARTDATE = "startDate";

    @Inject
    MyConfig config;

    @Inject
    CandleService candleService;

    /**
     * Resets the standalone ATR calculation flags and recalculates ATR from
     * candle history.
     */
    public void calcOnlyAtr() {
        config.setRunProduction(false);
        config.getCandleColl().updateMany(eq(FLAG, true), set(FLAG, false));
        calculateAtr();
        config.setRunProduction(true);
    }

    /**
     * Counts candles marked as having a calculated ATR.
     *
     * @return the number of candles with {@code atr.calcAtr} set to {@code true}
     */
    public long countCalculatedAtr() {
        return config.getCandleColl().countDocuments(eq(FLAG, true));
    }

    /**
     * Calculates and saves True Range and 14-candle ATR for calculated candles
     * whose ATR flag is false or missing. Processes candles in chronological order
     * and stores zero for ATR when fewer than 14 candles are available.
     */
    public void calculateAtr() {
        // Older candles may not have an ATR flag yet.
        List<CandleDTO> candleList = config.getCandleColl()
                .find(and(eq("calcCandle", true), ne(FLAG, true)))
                .sort(Sorts.ascending(STARTDATE))
                .into(new ArrayList<>());

        //True Range
        for (CandleDTO candle : candleList) {

            // True Range
            this.calculateTr(candle);

            //Atr14
            List<CandleDTO> atrHistory = config.getCandleColl()
                    .find(and(eq("calcCandle", true), lte(STARTDATE, candle.getStartDate())))
                    .sort(Sorts.descending(STARTDATE))
                    .limit(ATR_PERIOD + 1)
                    .into(new ArrayList<>());

            BigDecimal atr;
            if (atrHistory.size() < ATR_PERIOD) {
                atr = BigDecimal.ZERO.setScale(ATR_SCALE);
            } else if (atrHistory.size() == ATR_PERIOD) {
                // Seed Wilder's ATR with the simple average of the first 14 true ranges.
                atr = calculateInitialAtr(atrHistory);
            } else {
                // The query is descending and includes the current candle at index 0.
                BigDecimal previousAtr = atrHistory.get(1).getAtr().getAtr14();
                atr = calculateWilderAtr(previousAtr, candle.getAtr().getTr());
            }

            candle.getAtr().setAtr14(atr);
            candle.getAtr().setCalcAtr(true);
            this.saveAtr(candle);
        }
    }

    /**
     * Seeds Wilder's ATR with the simple average of the first ATR_PERIOD true ranges.
     *
     * @param atrHistory the first complete ATR_PERIOD candles, each with calculated TR
     * @return the initial ATR, rounded to two decimal places using HALF_UP
     */
    static BigDecimal calculateInitialAtr(List<CandleDTO> atrHistory) {
        BigDecimal sumTr = BigDecimal.ZERO;
        for (CandleDTO candle : atrHistory) {
            sumTr = sumTr.add(candle.getAtr().getTr());
        }
        return sumTr.divide(BigDecimal.valueOf(ATR_PERIOD), ATR_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Applies Wilder's recursive smoothing to the previous ATR and current true range.
     *
     * @param previousAtr the previous candle's ATR
     * @param currentTr the current candle's true range
     * @return the smoothed ATR, rounded to two decimal places using HALF_UP
     */
    static BigDecimal calculateWilderAtr(BigDecimal previousAtr, BigDecimal currentTr) {
        BigDecimal weightedTr = previousAtr.multiply(BigDecimal.valueOf(ATR_PERIOD - 1)).add(currentTr);
        return weightedTr.divide(BigDecimal.valueOf(ATR_PERIOD), ATR_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Calculates and saves the candle's True Range. Uses the largest of the
     * high-low range and the absolute differences between the previous close and
     * current high or low. With no previous candle, uses the high-low range.
     *
     * @param candle the candle whose True Range to calculate
     */
    private void calculateTr(CandleDTO candle) {

        CandleDTO prev = candleService.getPrev(candle.getStartDate());
        BigDecimal tr;

        //True Range
        if (prev == null) {
            tr = candle.getHigh().subtract(candle.getLow());
        } else {
            BigDecimal hl = candle.getHigh().subtract(candle.getLow());
            BigDecimal hpc = candle.getHigh().subtract(prev.getClose()).abs();
            BigDecimal lpc = candle.getLow().subtract(prev.getClose()).abs();
            tr = hl.max(hpc).max(lpc);

        }
        candle.getAtr().setTr(tr);
        this.saveAtr(candle);
    }

    /**
     * Persists ATR changes by replacing the entire candle document in MongoDB.
     *
     * @param candle the updated candle, whose ID identifies the document to replace
     */
    private void saveAtr(CandleDTO candle) {
        config.getCandleColl()
                .replaceOne(eq("_id", candle.getId()), candle);
    }
}
