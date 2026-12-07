package rgt.kraqus.calc;

import java.math.BigDecimal;

/**
 *
 * @author rgt
 */
public class AtrDTO {
        private boolean calcAtr = false;
        private BigDecimal tr = BigDecimal.ZERO;
        private BigDecimal atr14 = BigDecimal.ZERO;

    public AtrDTO() {
    }

    public boolean isCalcAtr() {
        return calcAtr;
    }

    public void setCalcAtr(boolean calcAtr) {
        this.calcAtr = calcAtr;
    }

    public BigDecimal getTr() {
        return tr;
    }

    public void setTr(BigDecimal tr) {
        this.tr = tr;
    }

    public BigDecimal getAtr14() {
        return atr14;
    }

    public void setAtr14(BigDecimal atr14) {
        this.atr14 = atr14;
    }
        
        
}
