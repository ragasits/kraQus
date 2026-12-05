package rgt.kraqus.calc;

import java.math.BigDecimal;
import org.bson.codecs.pojo.annotations.BsonCreator;
import org.bson.codecs.pojo.annotations.BsonProperty;

/** Mongo-persisted indicator values for one candle. */
public class OscillatorDTO {
    private boolean calcOscillator;
    private BigDecimal stochK14;
    private BigDecimal stochD14;
    private BigDecimal stochRSI14;
    private BigDecimal williamsR14;

    public OscillatorDTO() {}

    // Read the old MongoDB field without writing it back. The new field takes precedence.
    @BsonCreator
    public OscillatorDTO(@BsonProperty("calcOscillator") Boolean calcOscillator,
            @BsonProperty("calculated") Boolean calculated) {
        this.calcOscillator = Boolean.TRUE.equals(calcOscillator != null ? calcOscillator : calculated);
    }

    public boolean isCalcOscillator() { return calcOscillator; }
    public void setCalcOscillator(boolean calcOscillator) { this.calcOscillator = calcOscillator; }

    public BigDecimal getStochK14() { return stochK14; }
    public void setStochK14(BigDecimal stochK14) { this.stochK14 = stochK14; }
    public BigDecimal getStochD14() { return stochD14; }
    public void setStochD14(BigDecimal stochD14) { this.stochD14 = stochD14; }
    public BigDecimal getStochRSI14() { return stochRSI14; }
    public void setStochRSI14(BigDecimal stochRSI14) { this.stochRSI14 = stochRSI14; }
    public BigDecimal getWilliamsR14() { return williamsR14; }
    public void setWilliamsR14(BigDecimal williamsR14) { this.williamsR14 = williamsR14; }
}
