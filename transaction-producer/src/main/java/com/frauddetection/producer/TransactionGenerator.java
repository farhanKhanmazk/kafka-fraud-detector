package com.frauddetection.producer;

import com.frauddetection.common.model.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Generates realistic-looking card transactions, with some fraud mixed in on purpose
 * so the detector has something to catch.
 */
public class TransactionGenerator {

    private static final String[] CITIES = {
            "Mumbai", "Delhi", "Bengaluru", "Hyderabad", "Chennai", "Kolkata", "Pune", "Jaipur"
    };
    private static final String[] FOREIGN_CITIES = {"London", "Dubai", "Singapore", "New York"};
    private static final String[] MERCHANTS = {
            "Amazon", "Flipkart", "Swiggy", "Zomato", "BigBasket", "Myntra", "Uber", "IRCTC", "Croma"
    };

    private final Random random;
    private final List<Card> cards = new ArrayList<>();
    private final double fraudProbability;

    /** A card always belongs to one user and normally shops in one home city. */
    private record Card(String cardId, String userId, String homeCity) {
    }

    public TransactionGenerator(int numberOfCards, double fraudProbability, long seed) {
        this.random = new Random(seed);
        this.fraudProbability = fraudProbability;
        for (int i = 1; i <= numberOfCards; i++) {
            cards.add(new Card(
                    "card-%04d".formatted(i),
                    "user-%04d".formatted(i),
                    CITIES[random.nextInt(CITIES.length)]));
        }
    }

    /**
     * Returns the next batch to send. Usually one normal transaction; sometimes a burst
     * of transactions that simulates a fraud scenario.
     */
    public List<Transaction> nextBatch() {
        Card card = cards.get(random.nextInt(cards.size()));
        if (random.nextDouble() >= fraudProbability) {
            return List.of(normal(card));
        }
        return switch (random.nextInt(3)) {
            case 0 -> highAmount(card);
            case 1 -> velocityBurst(card);
            default -> impossibleTravel(card);
        };
    }

    private Transaction normal(Card card) {
        return build(card, card.homeCity(), randomAmount(100, 15_000));
    }

    /** One very large purchase. */
    private List<Transaction> highAmount(Card card) {
        return List.of(build(card, card.homeCity(), randomAmount(150_000, 500_000)));
    }

    /** Several small purchases fired off in quick succession, like a card-testing attack. */
    private List<Transaction> velocityBurst(Card card) {
        List<Transaction> burst = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            burst.add(build(card, card.homeCity(), randomAmount(10, 500)));
        }
        return burst;
    }

    /** A purchase at home, then one abroad seconds later. */
    private List<Transaction> impossibleTravel(Card card) {
        String abroad = FOREIGN_CITIES[random.nextInt(FOREIGN_CITIES.length)];
        return List.of(
                build(card, card.homeCity(), randomAmount(500, 5_000)),
                build(card, abroad, randomAmount(5_000, 50_000)));
    }

    private Transaction build(Card card, String city, BigDecimal amount) {
        return new Transaction(
                UUID.randomUUID().toString(),
                card.userId(),
                card.cardId(),
                amount,
                "INR",
                city,
                MERCHANTS[random.nextInt(MERCHANTS.length)],
                System.currentTimeMillis());
    }

    private BigDecimal randomAmount(double min, double max) {
        double value = min + (max - min) * random.nextDouble();
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
