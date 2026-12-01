package rgt.kraqus.calc;

import java.math.BigDecimal;
import org.bson.codecs.pojo.annotations.BsonIgnore;
import org.bson.codecs.pojo.annotations.BsonProperty;

/** Mongo-persisted indicator values for one candle. */
public class PriceActionDTO {
    private boolean calcPriceAction;
    private boolean calcPriceActionSet;
    private Boolean fractalDown;
    private Boolean fractalUp;
    private Integer barsSinceFractalDown;
    private Integer barsSinceFractalUp;
    private BigDecimal distSwingLow;
    private BigDecimal distSwingHigh;
    private Boolean bullHammer;
    private Boolean bearShootingStar;
    private Boolean bullEngulfing;
    private Boolean bearEngulfing;
    private Boolean doji;
    private BigDecimal bollingerPctB;
    private BigDecimal donchianPctB20;

    public boolean isCalcPriceAction() { return calcPriceAction; }
    public void setCalcPriceAction(boolean calcPriceAction) {
        this.calcPriceAction = calcPriceAction;
        this.calcPriceActionSet = true;
    }

    // Read the old MongoDB field without writing it back. The new field takes precedence.
    @BsonIgnore
    public boolean isLegacyCalculated() { return calcPriceAction; }

    @BsonProperty("calculated")
    public void setLegacyCalculated(boolean calculated) {
        if (!calcPriceActionSet) {
            this.calcPriceAction = calculated;
        }
    }

    public Boolean getFractalDown() { return fractalDown; }
    public void setFractalDown(Boolean fractalDown) { this.fractalDown = fractalDown; }
    public Boolean getFractalUp() { return fractalUp; }
    public void setFractalUp(Boolean fractalUp) { this.fractalUp = fractalUp; }
    public Integer getBarsSinceFractalDown() { return barsSinceFractalDown; }
    public void setBarsSinceFractalDown(Integer barsSinceFractalDown) { this.barsSinceFractalDown = barsSinceFractalDown; }
    public Integer getBarsSinceFractalUp() { return barsSinceFractalUp; }
    public void setBarsSinceFractalUp(Integer barsSinceFractalUp) { this.barsSinceFractalUp = barsSinceFractalUp; }
    public BigDecimal getDistSwingLow() { return distSwingLow; }
    public void setDistSwingLow(BigDecimal distSwingLow) { this.distSwingLow = distSwingLow; }
    public BigDecimal getDistSwingHigh() { return distSwingHigh; }
    public void setDistSwingHigh(BigDecimal distSwingHigh) { this.distSwingHigh = distSwingHigh; }
    public Boolean getBullHammer() { return bullHammer; }
    public void setBullHammer(Boolean bullHammer) { this.bullHammer = bullHammer; }
    public Boolean getBearShootingStar() { return bearShootingStar; }
    public void setBearShootingStar(Boolean bearShootingStar) { this.bearShootingStar = bearShootingStar; }
    public Boolean getBullEngulfing() { return bullEngulfing; }
    public void setBullEngulfing(Boolean bullEngulfing) { this.bullEngulfing = bullEngulfing; }
    public Boolean getBearEngulfing() { return bearEngulfing; }
    public void setBearEngulfing(Boolean bearEngulfing) { this.bearEngulfing = bearEngulfing; }
    public Boolean getDoji() { return doji; }
    public void setDoji(Boolean doji) { this.doji = doji; }
    public BigDecimal getBollingerPctB() { return bollingerPctB; }
    public void setBollingerPctB(BigDecimal bollingerPctB) { this.bollingerPctB = bollingerPctB; }
    public BigDecimal getDonchianPctB20() { return donchianPctB20; }
    public void setDonchianPctB20(BigDecimal donchianPctB20) { this.donchianPctB20 = donchianPctB20; }
}
