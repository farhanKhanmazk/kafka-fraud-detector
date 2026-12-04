# Quick Start Guide

Get the fraud detection system running in 5 minutes.

## Prerequisites

- JDK 21+
- Maven 3.9+
- Docker Desktop

## 1️⃣ Start Kafka

```bash
docker compose up -d
```

This starts:
- **Kafka broker** (port 9092)
- **Kafka UI** at http://localhost:8080
- Auto-creates the 3 required topics

Verify it's healthy:
```bash
docker compose logs kafka
```

## 2️⃣ Build & Test

```bash
mvn clean package
```

This builds all 4 modules and runs tests.

## 3️⃣ Run the System

Open 3 terminals and run each app:

**Terminal 1 - Fraud Detection Stream Processor:**
```bash
java -jar fraud-detection-streams/target/fraud-detection-streams.jar
```

**Terminal 2 - Alert Consumer:**
```bash
java -jar alert-consumer/target/alert-consumer.jar
```

**Terminal 3 - Transaction Producer:**
```bash
java -jar transaction-producer/target/transaction-producer.jar
```

## 4️⃣ Watch the Alerts

The alert consumer prints fraud alerts to the terminal:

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

## 5️⃣ Explore the Data

Open **Kafka UI** at http://localhost:8080 to browse:
- Topics: `transactions`, `fraud-alerts`, `approved-transactions`
- Messages and their payloads
- Consumer groups and lag

## 🔧 Configuration

Set environment variables to tune behavior:

```bash
# Transactions per second (default: 5)
export TPS=10

# Number of simulated cards (default: 50)
export CARDS=100

# Fraud probability 0-1 (default: 0.05)
export FRAUD_PROBABILITY=0.1

# Kafka bootstrap servers (default: localhost:9092)
export KAFKA_BOOTSTRAP_SERVERS=localhost:9092
```

Then run the apps with these variables set.

## 📊 Scale Out

Start a second instance of any service:

```bash
# Second fraud detector (shares partitions with the first)
java -jar fraud-detection-streams/target/fraud-detection-streams.jar

# Kafka rebalances and both instances process data
```

Stop one, the other takes over. This demonstrates stateful stream processing with failover.

## 🧪 Run Tests

```bash
mvn test
```

Tests run with an embedded `TopologyTestDriver`—no Kafka needed.

## 🛑 Cleanup

Stop the apps (Ctrl+C in each terminal), then stop Kafka:

```bash
docker compose down
```

## Need Help?

- See the [README.md](README.md) for detailed architecture
- See the [CONTRIBUTING.md](CONTRIBUTING.md) to contribute
- Check [Kafka Streams docs](https://kafka.apache.org/documentation/streams/)
