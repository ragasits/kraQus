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
import rgt.kraqus.calc.BollingerService;
import rgt.kraqus.calc.CandleDTO;
import rgt.kraqus.calc.CandleService;
import rgt.kraqus.calc.CciService;
import rgt.kraqus.calc.MacdService;
import rgt.kraqus.calc.MovingAverageService;
import rgt.kraqus.calc.RsiService;
import rgt.kraqus.calc.TrendService;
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

    private volatile boolean regenerationPending;
    private RegenerationResult regenerationResult; // Guarded by this bean's monitor.

    private record RegenerationResult(boolean succeeded, String message) implements Serializable {}

    @Inject
    private ProdService prodService;

    @Inject
    ManagedExecutor executor;

    /**
     * Starts candle regeneration in the background unless a previous run is
     * still pending in this session.
     */
    public synchronized void onRegenerateCandle() {
        if (regenerationPending) {
            return;
        }

        regenerationPending = true;
        try {
            executor.execute(this::regenerateCandles);
        } catch (RejectedExecutionException e) {
            regenerationPending = false;
            Log.error("Could not start candle regeneration", e);
            addErrorMsg("Could not start candle regeneration.");
            return;
        }
        addInfoMsg("Candle regeneration started.");
    }

    /**
     * Rebuilds the candles on a worker thread and records the outcome for the
     * next poll without accessing the Faces request.
     */
    private void regenerateCandles() {
        RegenerationResult result;
        try {
            Log.info("Start: regenerateAllCandles");
            prodService.regenerateAllCandles();
            Log.info("Finish: regenerateAllCandles");
            result = new RegenerationResult(true, "Candle regeneration done.");
        } catch (MyException e) {
            Log.error("Candle regeneration failed", e);
            result = new RegenerationResult(false, e.getMessage());
        } catch (RuntimeException e) {
            Log.error("Candle regeneration failed", e);
            result = new RegenerationResult(false, "Candle regeneration failed.");
        }
        synchronized (this) {
            regenerationResult = result;
        }
    }

    /**
     * Indicates whether the index page should continue polling.
     *
     * @return {@code true} if regeneration is running or its result has not
     *         yet been reported
     */
    public boolean isRegenerationPending() {
        return regenerationPending;
    }

    /**
     * Reports the completed regeneration result as a Faces message and clears
     * the pending flag to stop polling. Does nothing while no result is ready.
     */
    public synchronized void onRegenerationPoll() {
        RegenerationResult result = regenerationResult;
        if (result == null) {
            return;
        }

        // Publish the outcome on the Faces request, not on the worker thread.
        if (result.succeeded()) {
            addInfoMsg(result.message());
        } else {
            addErrorMsg(result.message());
        }
        regenerationResult = null;
        regenerationPending = false;
    }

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
    private TrendService trendService;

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

    public long getCalculatedTrendCount() {
        return trendService.countCalculatedTrend();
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
