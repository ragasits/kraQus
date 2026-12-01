package rgt.kraqus.calc;

import java.math.BigDecimal;
import org.bson.codecs.pojo.annotations.BsonIgnore;
import org.bson.codecs.pojo.annotations.BsonProperty;

/** Mongo-persisted indicator values for one candle. */
public class VolumeDTO {
    private boolean calcVolume;
    private boolean calcVolumeSet;
    private BigDecimal obv;
    private BigDecimal mfi14;
    private BigDecimal cmf20;
    private BigDecimal adLine;

    public boolean isCalcVolume() { return calcVolume; }
    public void setCalcVolume(boolean calcVolume) {
        this.calcVolume = calcVolume;
        this.calcVolumeSet = true;
    }

    // Read the old MongoDB field without writing it back. The new field takes precedence.
    @BsonIgnore
    public boolean isLegacyCalculated() { return calcVolume; }

    @BsonProperty("calculated")
    public void setLegacyCalculated(boolean calculated) {
        if (!calcVolumeSet) {
            this.calcVolume = calculated;
        }
    }

    public BigDecimal getObv() { return obv; }
    public void setObv(BigDecimal obv) { this.obv = obv; }
    public BigDecimal getMfi14() { return mfi14; }
    public void setMfi14(BigDecimal mfi14) { this.mfi14 = mfi14; }
    public BigDecimal getCmf20() { return cmf20; }
    public void setCmf20(BigDecimal cmf20) { this.cmf20 = cmf20; }
    public BigDecimal getAdLine() { return adLine; }
    public void setAdLine(BigDecimal adLine) { this.adLine = adLine; }
}
