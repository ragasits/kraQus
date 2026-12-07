package rgt.kraqus.web;

import io.quarkus.logging.Log;
import java.io.Serializable;

import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.util.Date;
import java.util.concurrent.RejectedExecutionException;
import org.eclipse.microprofile.context.ManagedExecutor;
import rgt.kraqus.MyConfig;
import rgt.kraqus.MyException;
import rgt.kraqus.calc.AtrService;
import rgt.kraqus.calc.BollingerService;
import rgt.kraqus.calc.CandleDTO;
import rgt.kraqus.calc.CandleService;
import rgt.kraqus.calc.CciService;
import rgt.kraqus.calc.MacdService;
import rgt.kraqus.calc.MovingAverageService;
import rgt.kraqus.calc.RsiService;
import rgt.kraqus.get.TradePairDTO;
import rgt.kraqus.get.TradeService;
import rgt.kraqus.prod.ProdService;

/**
 * JSF bean for Index page
 *
 * @author rgt
 */
@SessionScoped
@Named(value = "indexBean")
public class IndexBean implements Serializable {

    private static final long serialVersionUID = 1L;

    private volatile boolean candleJobPending;
    private CandleJobResult candleJobResult; // Guarded by this bean's monitor.

    private record CandleJobResult(boolean succeeded, String message) implements Serializable {}

    @FunctionalInterface
    private interface CandleJob {
        void run() throws MyException;
    }

    @Inject
    private ProdService prodService;

    @Inject
    ManagedExecutor executor;

    @Inject
    private MyConfig config;

    @Inject
    private TradeService tradeService;

    @Inject
    private CandleService candleService;

    @Inject
    private BollingerService bollingerService;

    @Inject
    private CciService cciService;

    @Inject
    private MacdService macdService;

    @Inject
    private MovingAverageService movingAverageService;

    @Inject
    private RsiService rsiService;

    @Inject
    private AtrService atrService;

    public boolean isRunProduction() {
        return config.isRunProduction();
    }

    /**
     * getFirst Trade
     *
     * @return
     */
    public Date getFirstTradeDate() {
        TradePairDTO trade = tradeService.getFirst();
        if (trade != null) {
            return trade.getTimeDate();
        }
        return null;
    }

    /**
     * Get last trade
     *
     * @return
     */
    public Date getLastTradeDate() {
        TradePairDTO trade = tradeService.getLast();
        if (trade != null) {
            return trade.getTimeDate();
        }
        return null;
    }

    /**
     * Get first Candle
     *
     * @return
     */
    public Date getFirstCandleDate() {
        CandleDTO dto = candleService.getFirst();
        if (dto != null) {
            return dto.getStartDate();
        }
        return null;
    }

    /**
     * Get Last Candle
     *
     * @return
     */
    public Date getLastCandleDate() {
        CandleDTO dto = candleService.getLast();
        if (dto != null) {
            return dto.getStartDate();
        }
        return null;
    }

    public long getCalculatedCandleCount() {
        return candleService.countCalculatedCandles();
    }

    public long getCalculatedMovingAverageCount() {
        return movingAverageService.countCalculatedMovingAverages();
    }

    public long getCalculatedBollingerCount() {
        return bollingerService.countCalculatedBollinger();
    }

    public long getCalculatedRsiCount() {
        return rsiService.countCalculatedRsi();
    }

    public long getCalculatedMacdCount() {
        return macdService.countCalculatedMacd();
    }

    public long getCalculatedCciCount() {
        return cciService.countCalculatedCci();
    }

    public long getCalculatedAtrCount() {
        return atrService.countCalculatedAtr();
    }

    public void onRegenerateCandle() {
        startCandleJob("Candle regeneration", () -> prodService.regenerateAllCandles());
    }

    public void onCalcOnlyAtr() {
        startCandleJob("ATR recalculation", () -> atrService.calcOnlyAtr());
    }

    /**
     * Submits a candle job to the managed executor unless this session already
     * has a running job or an outcome that has not yet been reported. Reports
     * whether submission succeeded and clears the pending flag if rejected.
     *
     * @param name the job label used in logs and Faces messages
     * @param job the candle operation to run in the background
     */
    private synchronized void startCandleJob(String name, CandleJob job) {
        if (candleJobPending) {
            return;
        }

        candleJobPending = true;
        try {
            executor.execute(() -> runCandleJob(name, job));
        } catch (RejectedExecutionException e) {
            candleJobPending = false;
            Log.error("Could not start: " + name, e);
            addErrorMsg(name + " could not be started.");
            return;
        }
        addInfoMsg(name + " started.");
    }

    /**
     * Runs the candle operation on the executor and records its success or
     * failure for {@link #onCandleJobPoll()} to report on a Faces request.
     * The job stays pending until the poll reports the outcome.
     *
     * @param name the job label used in logs and outcome messages
     * @param job the candle operation to execute
     */
    private void runCandleJob(String name, CandleJob job) {
        CandleJobResult result;
        try {
            Log.info("Start: " + name);
            job.run();
            Log.info("Finish: " + name);
            result = new CandleJobResult(true, name + " done.");
        } catch (MyException e) {
            Log.error(name + " failed", e);
            result = new CandleJobResult(false, e.getMessage());
        } catch (RuntimeException e) {
            Log.error(name + " failed", e);
            result = new CandleJobResult(false, name + " failed.");
        }
        synchronized (this) {
            candleJobResult = result;
        }
    }

    /** Returns whether a candle job is running or its result has not yet been reported. */
    public boolean isCandleJobPending() {
        return candleJobPending;
    }

    /** Reports the outcome on the Faces request and clears the pending flag to stop polling. */
    public synchronized void onCandleJobPoll() {
        CandleJobResult result = candleJobResult;
        if (result == null) {
            return;
        }

        if (result.succeeded()) {
            addInfoMsg(result.message());
        } else {
            addErrorMsg(result.message());
        }
        candleJobResult = null;
        candleJobPending = false;
    }

    /**
     * Add error message to the GUI
     *
     * @param msg
     */
    private void addErrorMsg(String msg) {
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_ERROR, msg, null));
    }

    /**
     * Add info message to the GUI
     *
     * @param msg
     */
    private void addInfoMsg(String msg) {
        FacesContext.getCurrentInstance().addMessage(null, new FacesMessage(FacesMessage.SEVERITY_INFO, msg, null));
    }

}
