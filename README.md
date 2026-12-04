# Real-Time Fraud Detector (Java + Apache Kafka)

A streaming system that scores card payments as they happen and flags suspicious ones
within milliseconds, built with **Java 21**, **Apache Kafka 4** and **Kafka Streams**.

![Animated overview: a card used in Mumbai and London 4 minutes apart is flagged, transactions flow through Kafka Streams to alerts or approved, and the three fraud rules are shown](assets/fraud-detector-showcase.gif)

Built by [Farhan Khan](https://farhankhan.tech).

```
┌──────────────────────┐   transactions   ┌─────────────────────────┐   fraud-alerts    ┌────────────────────┐
│ transaction-producer │ ───────────────► │ fraud-detection-streams │ ────────────────► │   alert-consumer   │
│  (publisher)         │                  │  (Kafka Streams + state)│                   │  (notify / store)  │
└──────────────────────┘                  └────────────┬────────────┘                   └────────────────────┘
                                                       │ approved-transactions
                                                       ▼
                                             analytics / downstream
```

## Modules

| Module | Role | Key Kafka concepts |
|---|---|---|
| `common` | Shared `Transaction` / `FraudAlert` models, topic names, JSON serde | Serialization |
| `transaction-producer` | Simulates a payment gateway and publishes transactions, with fraud injected on purpose | Message keys, partitioning, `acks=all`, idempotent producer |
| `fraud-detection-streams` | Runs the fraud rules and routes each transaction to `fraud-alerts` or `approved-transactions` | Kafka Streams, state stores, changelog topics, `split()` branching, exactly-once |
| `alert-consumer` | Reads alerts and acts on them (prints them now; add email, Slack or a DB here) | Consumer groups, manual offset commits, `read_committed` |

## Fraud rules

| Rule | Fires when | Default |
|---|---|---|
| `HIGH_AMOUNT` | One transaction is above the limit | > ₹1,00,000 |
| `VELOCITY` | Too many transactions on one card in a short window | > 5 in 1 minute |
| `IMPOSSIBLE_TRAVEL` | The same card is used in two different cities close together | within 10 minutes |

Thresholds are set in [`FraudRules`](fraud-detection-streams/src/main/java/com/frauddetection/streams/FraudRules.java).

### How the stateful detection works

Transactions are keyed by `cardId`, so all events for a card go to the same partition, in
order, and are handled by the same stream task. The processor keeps each card's recent
transactions in a RocksDB **state store**. Kafka Streams backs that store with a changelog
topic, so the history survives crashes and moves with the partition when you add instances.

## Prerequisites

- JDK 21+
- Maven 3.9+
- Docker Desktop

## Running it

```bash
# 1. Start Kafka, create the topics, and open the Kafka UI at http://localhost:8080
docker compose up -d

# 2. Build everything and run the tests
mvn clean package

# 3. Start each app in its own terminal
java -jar fraud-detection-streams/target/fraud-detection-streams.jar
java -jar alert-consumer/target/alert-consumer.jar
java -jar transaction-producer/target/transaction-producer.jar
```

Within a few seconds the alert consumer starts printing alerts like:

```
================ FRAUD ALERT ================
Card:     card-0017 (user-0017)
Amount:   23874.12 INR
Where:    Croma, London
When:     2026-12-04T10:15:32.118Z
Reasons:  [IMPOSSIBLE_TRAVEL]
          - Used in Pune and London within 0 seconds
=============================================
```

### Producer settings (environment variables)

| Variable | Default | Meaning |
|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Broker address (all apps) |
| `TPS` | `5` | Batches sent per second |
| `CARDS` | `50` | Number of simulated cards |
| `FRAUD_PROBABILITY` | `0.05` | Chance that a batch is a fraud scenario |

### Try scaling out

Start a second copy of `fraud-detection-streams` or `alert-consumer`. Kafka rebalances and
the copies share the 3 partitions. Stop one, and the others take over its partitions and
its state.

## Tests

`FraudDetectionTopologyTest` runs the real topology with `TopologyTestDriver`, with no broker
needed:

```bash
mvn test
```

## Ideas for next steps

- Save alerts to PostgreSQL and serve them over a REST API
- Live dashboard over WebSocket
- Avro + Schema Registry instead of JSON
- A merchant blocklist as a `KTable`, joined to the transaction stream
- Interactive queries to look up a card's recent history
- A punctuator to clear state for cards that have gone quiet
- Integration tests with Testcontainers
