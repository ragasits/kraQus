package rgt.kraqus.calc;

import java.math.BigDecimal;
import org.bson.codecs.pojo.annotations.BsonIgnore;
import org.bson.codecs.pojo.annotations.BsonProperty;

/** Mongo-persisted indicator values for one candle. */
public class OscillatorDTO {
    private boolean calcOscillator;
    private boolean calcOscillatorSet;
    private BigDecimal stochK14;
    private BigDecimal stochD14;
    private BigDecimal stochRSI14;
    private BigDecimal williamsR14;

    public boolean isCalcOscillator() { return calcOscillator; }
    public void setCalcOscillator(boolean calcOscillator) {
        this.calcOscillator = calcOscillator;
        this.calcOscillatorSet = true;
    }

    // Read the old MongoDB field without writing it back. The new field takes precedence.
    @BsonIgnore
    public boolean isLegacyCalculated() { return calcOscillator; }

    @BsonProperty("calculated")
    public void setLegacyCalculated(boolean calculated) {
        if (!calcOscillatorSet) {
            this.calcOscillator = calculated;
        }
    }

    public BigDecimal getStochK14() { return stochK14; }
    public void setStochK14(BigDecimal stochK14) { this.stochK14 = stochK14; }
    public BigDecimal getStochD14() { return stochD14; }
    public void setStochD14(BigDecimal stochD14) { this.stochD14 = stochD14; }
    public BigDecimal getStochRSI14() { return stochRSI14; }
    public void setStochRSI14(BigDecimal stochRSI14) { this.stochRSI14 = stochRSI14; }
    public BigDecimal getWilliamsR14() { return williamsR14; }
    public void setWilliamsR14(BigDecimal williamsR14) { this.williamsR14 = williamsR14; }
}
