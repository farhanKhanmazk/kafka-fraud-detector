# Contributing to Kafka Real-Time Fraud Detector

Thank you for your interest in contributing! We welcome contributions from the community.

## Getting Started

1. Fork the repository
2. Clone your fork:
   ```bash
   git clone https://github.com/your-username/kafka-fraud-detector.git
   cd kafka-fraud-detector
   ```
3. Create a feature branch:
   ```bash
   git checkout -b feature/your-feature-name
   ```

## Development Setup

### Prerequisites
- JDK 21+
- Maven 3.9+
- Docker Desktop

### Build & Test
```bash
# Build the entire project
mvn clean package

# Run tests only
mvn test

# Start services for integration testing
docker compose up -d
```

## Code Guidelines

- **Java**: Follow Google's Java Style Guide
- **Naming**: Use clear, descriptive names for classes, methods, and variables
- **Comments**: Add comments for complex logic, but keep code self-documenting
- **Testing**: Add unit tests for new features
- **Logging**: Use SLF4J for logging; avoid System.out/err

## Commit Messages

Write clear, descriptive commit messages:
```
Add velocity-based fraud detection rule

Implemented a sliding window (1 minute) to detect when
a single card is used for more than 5 transactions.

Closes #42
```

## Submitting Changes

1. Push to your fork
2. Create a Pull Request with:
   - Clear description of changes
   - Reference to any related issues
   - Test results showing no regression

## Areas for Contribution

### Good First Issues
- Improving documentation
- Adding more fraud detection rules
- Enhancing test coverage
- Performance optimizations

### Ideas for Enhancement
- PostgreSQL persistence for alerts
- WebSocket dashboard
- Avro + Schema Registry support
- Merchant blocklist as a KTable join
- Interactive query API
- Integration tests with Testcontainers

## Questions?

Feel free to open an issue for questions or suggestions. We're here to help!

## License

By contributing, you agree that your contributions will be licensed under the MIT License.
