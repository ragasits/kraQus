package rgt.kraqus.learn;

import com.mongodb.BasicDBObject;
import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import static com.mongodb.client.model.Filters.gt;
import static com.mongodb.client.model.Filters.gte;
import static com.mongodb.client.model.Filters.lte;
import static com.mongodb.client.model.Filters.ne;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import rgt.kraqus.MyConfig;
import rgt.kraqus.MyException;
import rgt.kraqus.calc.CandleDTO;
import rgt.kraqus.calc.CandleService;
import weka.core.DenseInstance;
import weka.core.Instances;

/**
 * Learn Pairs Service
 *
 * @author rgt
 */
@ApplicationScoped

public class LearnPairService {

    private static final String BUYDATE = "buyDate";
    private static final String SELLDATE = "sellDate";
    private static final String PROFIT = "profit";

    private final AtomicBoolean isExecuting = new AtomicBoolean(false);

    @Inject
    private MyConfig config;

    @Inject
    private CandleService candleService;

    @Inject
    private LearnService learnService;

    /**
     * Get limited Learn Pairs
     *
     * @param limit
     * @return
     */
    public List<LearnPairDTO> get(int limit) {
        return config.getLearnPairlColl()
                .find()
                .sort(Sorts.ascending(BUYDATE))
                .limit(limit)
                .into(new ArrayList<>());
    }

    /**
     * Get the all LearnPairs Order by buyDate Desc
     *
     * @return
     */
    public List<LearnPairDTO> get() {
        return config.getLearnPairlColl()
                .find()
                .sort(Sorts.ascending(BUYDATE))
                .into(new ArrayList<>());
    }

    /**
     * Get LearnPairs where greater than buyDate Order by buyDate
     *
     * @param buytDate
     * @return
     */
    public List<LearnPairDTO> get(Date buytDate) {
        return config.getLearnPairlColl()
                .find(gt(BUYDATE, buytDate))
                .sort(Sorts.ascending(BUYDATE))
                .into(new ArrayList<>());
    }

    public List<LearnPairDTO> getBySellDate(Date sellDate) {
        return config.getLearnPairlColl()
                .find(gt(SELLDATE, sellDate))
                .sort(Sorts.ascending(SELLDATE))
                .into(new ArrayList<>());
    }

    /**
     * Get Learn Pairs where learn is true / false
     *
     * @param learn
     * @return
     */
    private List<LearnPairDTO> get(boolean learn) {
        return config.getLearnPairlColl()
                .find(eq("learn", learn))
                .sort(Sorts.ascending(BUYDATE))
                .into(new ArrayList<>());
    }

    /**
     * Get the first LearnPair
     *
     * @return
     */
    private LearnPairDTO getFirst() {
        return config.getLearnPairlColl()
                .find()
                .sort(Sorts.ascending(BUYDATE))
                .first();
    }

    /**
     * Get firsts LearnPair after the date
     *
     * @param date
     * @return
     */
    private LearnPairDTO getFirstAfter(Date date) {
        return config.getLearnPairlColl()
                .find(gte(BUYDATE, date))
                .sort(Sorts.ascending(BUYDATE))
                .first();
    }

    /**
     * Add one Learn Pair
     *
     * @param dto
     */
    public void add(LearnPairDTO dto) {
        config.getLearnPairlColl().insertOne(dto);
    }

    /**
     * Update LearnPair
     *
     * @param dto
     */
    public void update(LearnPairDTO dto) {
        config.getLearnPairlColl().replaceOne(
                eq("_id", dto.getId()), dto);
    }

    /**
     * Delete all Learn Pairs
     */
    public void deleteAll() {
        BasicDBObject document = new BasicDBObject();
        config.getLearnPairlColl().deleteMany(document);
    }

    /**
     * Entry point for best-learn processing. Guarantees only a single execution
     * at a time and delegates to the unique filtering routine.
     */
    public void bestLearns() {
        if (isExecuting.compareAndSet(false, true)) {
            try {
                Log.info("Start: bestLearns");
                this.bestLearnUnique();
                this.bestLearnOverlap();
            } finally {
                isExecuting.set(false);
            }
        } else {
            Log.info("Method already executing: generate");
        }
    }

    /**
     * Scans the entire learn-pair list and flags any entry whose buy date
     * matches the sell date of another entry. The process runs in three stages:
     * <ol>
     * <li>Fetch every learn pair ordered by buy date.</li>
     * <li>Reset previously marked {@link LearnPairType#NotUnique} records to
     * {@link LearnPairType#Default}.</li>
     * <li>Build an index of sell dates and, for each pair, mark it as
     * {@code NotUnique} if another record sells at the same instant that it
     * intends to buy.</li>
     * </ol>
     * Only records with a real counterpart are updated, minimizing writes and
     * keeping the evaluation deterministic across runs.
     */
    private void bestLearnUnique() {

        List<LearnPairDTO> pairList = this.get();

        if (pairList.size() < 2) {
            Log.debug("bestLearnUnique: not enough learn pairs to evaluate");
            return;
        }

        // Reset previously flagged duplicates so we can re-evaluate from scratch.
        config.getLearnPairlColl().updateMany(
                eq("type", LearnPairType.NotUnique),
                Updates.set("type", LearnPairType.Default));

        // Index sell dates so we can quickly find matches for a given buy date.
        Set<Long> sellDateIndex = new HashSet<>();
        for (LearnPairDTO pair : pairList) {
            Date sellDate = pair.getSellDate();
            if (sellDate != null) {
                sellDateIndex.add(sellDate.getTime());
            }
        }

        for (LearnPairDTO current : pairList) {
            Date buyDate = current.getBuyDate();
            boolean hasMatchingSellDate = false;

            if (buyDate != null && sellDateIndex.contains(buyDate.getTime())) {
                current.setType(LearnPairType.NotUnique);
                this.update(current);
            }
        }
    }

    /**
     * We're looking for the bests buy-sell items without overlap
     */
    private void bestLearnOverlap() {

        try {
            LearnPairDTO pair = this.getFirst();

            while (pair != null) {

                Log.debug("first:" + pair.getBuyDate() + "-" + pair.getSellDate());

                //Get the overlaps
                LearnPairDTO overlap = config.getLearnPairlColl()
                        .find(and(gte(BUYDATE, pair.getBuyDate()), lte(BUYDATE, pair.getSellDate()), ne("type", LearnPairType.NotUnique)))
                        .sort(Sorts.descending(PROFIT))
                        .first();

                if (overlap != null) {
                    Log.debug("overlap:" + overlap.getBuyDate() + "-" + overlap.getSellDate());

                    overlap.setType(LearnPairType.Learn);
                    this.update(overlap);

                    pair = this.getFirstAfter(overlap.getSellDate());
                } else {
                    pair = null;
                }

            }
        } finally {
            isExecuting.set(false);
        }
    }

    /**
     * Generate buy-sell positions
     *
     * @param scope
     * @param minProfitPercent
     */
    public void generate(int scope, int minProfitPercent) {

        if (isExecuting.compareAndSet(false, true)) {
            try {

                //Delete all 
                this.deleteAll();

                Log.info("Delete all: OK");

                //Get all candles
                List<CandleDTO> candleList = candleService.get();

                for (CandleDTO candle : candleList) {

                    LearnPairDTO learnPair = new LearnPairDTO(candle.getStartDate(), candle.getClose());

                    Date maxDate = null;
                    BigDecimal maxClose = BigDecimal.ZERO;
                    BigDecimal maxProfit = BigDecimal.ZERO;

                    //Get next 1000 candles
                    List<CandleDTO> nextCandleList = candleService.getNexts(candle.getStartDate(), scope);
                    for (CandleDTO next : nextCandleList) {

                        BigDecimal profit = next.getClose().subtract(candle.getClose());

                        if (profit.compareTo(maxProfit) == 1) {
                            maxDate = next.getStartDate();
                            maxClose = next.getClose();
                            maxProfit = profit;
                        }
                    }

                    BigDecimal minProfit = (learnPair.getBuyClose().divide(BigDecimal.valueOf(100)).multiply(BigDecimal.valueOf(minProfitPercent)));

                    if (minProfit.compareTo(maxProfit) == -1) {
                        //Save result

                        learnPair.setMinProfit(minProfit);
                        learnPair.setSellDate(maxDate);
                        learnPair.setSellClose(maxClose);
                        learnPair.setProfit(maxProfit);
                        learnPair.setType(LearnPairType.Default);

                        this.add(learnPair);
                    }
                }

                Log.info("Generate: OK");

            } finally {
                isExecuting.set(false);
            }
        } else {
            Log.info("Method already executing: generate");
        }

    }

    /**
     * Save generated learns
     *
     * @param learnName
     * @return
     */
    public String saveLearn(String learnName) throws MyException {

        //Delete the existing learns
        learnService.delete(learnName);

        List<LearnPairDTO> pairList = this.get(true);
        for (LearnPairDTO pair : pairList) {

            //Buy            
            LearnDTO dto = new LearnDTO();
            dto.setName(learnName);
            dto.setStartDate(pair.getBuyDate());
            dto.setClose(pair.getBuyClose());
            dto.setTrade("buy");
            learnService.add(dto);

            //Sell
            dto = new LearnDTO();
            dto.setName(learnName);
            dto.setStartDate(pair.getSellDate());
            dto.setClose(pair.getSellClose());
            dto.setTrade("sell");
            learnService.add(dto);

        }

        return "Save " + learnName + ": OK";
    }

    /**
     * Converts all LearnPairDTOs to Weka Instances.
     *
     * @return Instances containing all LearnPairDTO data.
     */
    public Instances toInstances() {
        Instances instances = new Instances("learnPair", LearnPairDTO.getAttributes(), 0);

        for (LearnPairDTO dto : this.get()) {
            DenseInstance instance = dto.getValues(instances);
            instances.add(instance);
        }
        return instances;
    }
}
