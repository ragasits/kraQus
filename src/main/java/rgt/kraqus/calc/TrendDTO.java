package rgt.kraqus.calc;

import java.math.BigDecimal;
import org.bson.codecs.pojo.annotations.BsonIgnore;
import org.bson.codecs.pojo.annotations.BsonProperty;

/** Mongo-persisted indicator values for one candle. */
public class TrendDTO {
    private boolean calcTrend;
    private boolean calcTrendSet;
    private BigDecimal atr14;
    private BigDecimal plusDI14;
    private BigDecimal minusDI14;
    private BigDecimal adx14;
    private BigDecimal adx28;
    private Boolean adxFalling;
    private BigDecimal priceSlope14;
    private BigDecimal rsiSlope14;
    private BigDecimal macdHistSlope14;
    private Boolean bullDiv;
    private Boolean bearDiv;
    private Boolean macdBullDiv;
    private Boolean macdBearDiv;
    private BigDecimal psar;
    private Boolean psarBull;
    private Boolean psarFlip;
    private BigDecimal roc5;
    private BigDecimal roc10;
    private BigDecimal roc20;

    public boolean isCalcTrend() { return calcTrend; }
    public void setCalcTrend(boolean calcTrend) {
        this.calcTrend = calcTrend;
        this.calcTrendSet = true;
    }

    // Read the old MongoDB field without writing it back. The new field takes precedence.
    @BsonIgnore
    public boolean isLegacyCalculated() { return calcTrend; }

    @BsonProperty("calculated")
    public void setLegacyCalculated(boolean calculated) {
        if (!calcTrendSet) {
            this.calcTrend = calculated;
        }
    }

    public BigDecimal getAtr14() { return atr14; }
    public void setAtr14(BigDecimal atr14) { this.atr14 = atr14; }
    public BigDecimal getPlusDI14() { return plusDI14; }
    public void setPlusDI14(BigDecimal plusDI14) { this.plusDI14 = plusDI14; }
    public BigDecimal getMinusDI14() { return minusDI14; }
    public void setMinusDI14(BigDecimal minusDI14) { this.minusDI14 = minusDI14; }
    public BigDecimal getAdx14() { return adx14; }
    public void setAdx14(BigDecimal adx14) { this.adx14 = adx14; }
    public BigDecimal getAdx28() { return adx28; }
    public void setAdx28(BigDecimal adx28) { this.adx28 = adx28; }
    public Boolean getAdxFalling() { return adxFalling; }
    public void setAdxFalling(Boolean adxFalling) { this.adxFalling = adxFalling; }
    public BigDecimal getPriceSlope14() { return priceSlope14; }
    public void setPriceSlope14(BigDecimal priceSlope14) { this.priceSlope14 = priceSlope14; }
    public BigDecimal getRsiSlope14() { return rsiSlope14; }
    public void setRsiSlope14(BigDecimal rsiSlope14) { this.rsiSlope14 = rsiSlope14; }
    public BigDecimal getMacdHistSlope14() { return macdHistSlope14; }
    public void setMacdHistSlope14(BigDecimal macdHistSlope14) { this.macdHistSlope14 = macdHistSlope14; }
    public Boolean getBullDiv() { return bullDiv; }
    public void setBullDiv(Boolean bullDiv) { this.bullDiv = bullDiv; }
    public Boolean getBearDiv() { return bearDiv; }
    public void setBearDiv(Boolean bearDiv) { this.bearDiv = bearDiv; }
    public Boolean getMacdBullDiv() { return macdBullDiv; }
    public void setMacdBullDiv(Boolean macdBullDiv) { this.macdBullDiv = macdBullDiv; }
    public Boolean getMacdBearDiv() { return macdBearDiv; }
    public void setMacdBearDiv(Boolean macdBearDiv) { this.macdBearDiv = macdBearDiv; }
    public BigDecimal getPsar() { return psar; }
    public void setPsar(BigDecimal psar) { this.psar = psar; }
    public Boolean getPsarBull() { return psarBull; }
    public void setPsarBull(Boolean psarBull) { this.psarBull = psarBull; }
    public Boolean getPsarFlip() { return psarFlip; }
    public void setPsarFlip(Boolean psarFlip) { this.psarFlip = psarFlip; }
    public BigDecimal getRoc5() { return roc5; }
    public void setRoc5(BigDecimal roc5) { this.roc5 = roc5; }
    public BigDecimal getRoc10() { return roc10; }
    public void setRoc10(BigDecimal roc10) { this.roc10 = roc10; }
    public BigDecimal getRoc20() { return roc20; }
    public void setRoc20(BigDecimal roc20) { this.roc20 = roc20; }
}
