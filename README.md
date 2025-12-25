# APEX Payment Rail

A modern, microservices-based payment infrastructure for instant cross-border USD/CAD transfers.

## 🚀 Quick Start

### Prerequisites

- **Docker Desktop** (4.0+)
- **Node.js** (18+) - For APEX CLI
- **Task** (task runner) - Install with: `brew install go-task`
- **jq** (JSON processor, optional) - Install with: `brew install jq`
- **AWS CLI** (optional, for LocalStack) - Install with: `brew install awscli`

### Setup

1. **Clone the repository**
   ```bash
   git clone <repository-url>
   cd apex
   ```

2. **Install APEX CLI**
   ```bash
   cd scripts && npm install && npm link
   ```
   Now you can use the `apex` command globally.

3. **Setup development environment**
   ```bash
   apex setup
   ```
   This will check prerequisites, start all services, and verify health.

4. **Run tests to verify setup**
   ```bash
   apex test transfer
   ```

## 📋 Available Commands

### APEX CLI Commands

The APEX CLI provides a user-friendly interface for managing the payment rail:

```bash
apex --help                    # Show all commands
apex setup                     # Setup development environment
apex health                    # Check service health
apex health --watch            # Monitor services continuously
apex test transfer             # Run end-to-end transfer test
apex services list             # List all services
apex services up               # Start all services
apex services down             # Stop all services
apex services logs [service]   # View service logs
apex db connect                # Connect to database
apex db migrate                # Run migrations
apex db seed                   # Seed test data
```

### Task Commands (Advanced)

For lower-level operations, you can still use Task commands:

```bash
task --list          # See all available tasks
task up              # Start all services
task down            # Stop all services
task build           # Build all services
task test            # Run all tests
task clean           # Clean everything
```

## ✨ Features

- **Instant Transfers**: Sub-10 second cross-border payments
- **Multi-Currency**: USD/CAD support with transparent FX
- **Institution Ready**: Built for banks, fintechs, and platforms
- **Compliance Built-in**: KYB, AML, and sanctions screening
- **99.95% Uptime**: High availability architecture
- **Developer Friendly**: SDKs in multiple languages

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        External Clients                      │
│   Banks (ISO 20022) │ Fintechs (REST) │ Platforms (SDKs)   │
└─────────────────────────────────────────────────────────────┘
                                │
┌─────────────────────────────────────────────────────────────┐
│                      API Gateway (Kong)                      │
└─────────────────────────────────────────────────────────────┘
                                │
┌─────────────────────────────────────────────────────────────┐
│                       Core Services                          │
│  Payment Orchestrator │ Ledger │ Treasury │ FX │ Compliance │
└─────────────────────────────────────────────────────────────┘
                                │
┌─────────────────────────────────────────────────────────────┐
│                     Data Layer                               │
│    PostgreSQL │ Redis │ Kafka │ Prometheus │ Jaeger         │
└─────────────────────────────────────────────────────────────┘
```

## 🚀 Quick Start

### Prerequisites

- Docker Desktop 4.0+ with 8GB RAM allocated
- Docker Compose 2.0+
- Make (optional but recommended)
- 20GB free disk space

### One-Command Setup

```bash
# Clone the repository
git clone https://github.com/apex/payment-rail.git
cd apex

# Start everything with one command
make dev
```

This will:
1. Start all infrastructure services
2. Initialize the database with schema and test data
3. Create Kafka topics
4. Setup LocalStack AWS resources
5. Start monitoring stack

**That's it!** Your local APEX environment is ready at:
- API Gateway: http://localhost:8000
- Admin Tools: See [Service URLs](#service-urls)

## 📖 Development Setup

### Step-by-Step Installation

1. **Clone and Navigate**
   ```bash
   git clone https://github.com/apex/payment-rail.git
   cd apex
   ```

2. **Start Infrastructure**
   ```bash
   # Using Make (recommended)
   make up

   # OR using Docker Compose directly
   docker compose up -d
   ```

3. **Verify Health**
   ```bash
   make health
   ```

4. **Initialize Resources**
   ```bash
   # Create Kafka topics
   make create-topics

   # Initialize AWS resources (LocalStack)
   make init-aws
   ```

### Service URLs

| Service | URL | Credentials |
|---------|-----|-------------|
| **API Gateway** | http://localhost:8000 | - |
| **Kong Admin** | http://localhost:8001 | - |
| **PostgreSQL** | localhost:5432 | apex_user / apex_password |
| **PgAdmin** | http://localhost:5050 | admin@apex.com / apex_admin |
| **Redis** | localhost:6379 | apex_redis_password |
| **RedisInsight** | http://localhost:8089 | - |
| **Kafka** | localhost:9092 | - |
| **Kafka UI** | http://localhost:8090 | - |
| **Grafana** | http://localhost:3000 | admin / apex_admin |
| **Prometheus** | http://localhost:9090 | - |
| **Jaeger** | http://localhost:16686 | - |
| **MailHog** | http://localhost:8025 | - |
| **LocalStack** | http://localhost:4566 | - |
| **WireMock** | http://localhost:8080 | - |
| **Fake US Bank** | http://localhost:8181 | - |
| **Fake CA Bank** | http://localhost:8182 | - |

### Common Commands

```bash
# Infrastructure Management
make up              # Start all services
make down            # Stop all services
make restart         # Restart all services
make clean           # Stop and remove all data
make status          # Show service status
make logs            # Tail all logs
make health          # Health check all services

# Database Management
make db-reset        # Reset database to initial state
make db-backup       # Backup database
make db-restore      # Restore from latest backup
make db-shell        # Open PostgreSQL shell
make db-gui          # Open PgAdmin

# Service Access
make redis-cli       # Open Redis CLI
make redis-gui       # Open RedisInsight
make kafka-ui        # Open Kafka UI
make grafana         # Open Grafana
make jaeger          # Open Jaeger
make mailhog         # Open MailHog

# Development
make dev             # Full development setup
make test            # Run tests
make lint            # Run linters
make build           # Build services
```

## 🏢 Services Overview

### Core Services (Implemented)

1. **Payment Orchestrator** ✅
   - Manages transfer lifecycle with saga pattern
   - Idempotency support
   - Async processing with compensation
   - Port: 8090

2. **Ledger Service** ✅
   - Double-entry accounting with cryptographic checksums
   - Immutable audit trail
   - Balance management
   - Port: 8091

3. **Treasury Service** 🚧
   - Liquidity pool management
   - Automated rebalancing
   - Risk assessment
   - Port: 8092

4. **FX Service** 🚧
   - Real-time rate aggregation
   - Quote generation
   - P&L tracking
   - Port: 8093

5. **Compliance Service** 🚧
   - KYB/AML screening
   - Sanctions checking
   - Risk scoring
   - Port: 8094

### Infrastructure Services

- **PostgreSQL**: Primary database
- **Redis**: Caching and sessions
- **Kafka**: Event streaming
- **Kong**: API Gateway
- **Prometheus + Grafana**: Monitoring
- **Jaeger**: Distributed tracing

### Test Infrastructure

- **Fake Banks**: Simulated US and Canadian banks
- **WireMock**: Mock external APIs
- **LocalStack**: AWS services locally
- **MailHog**: Email testing

## 🧪 Testing

### Test Data

The system comes pre-seeded with:
- 15 test institutions (banks, fintechs, platforms)
- 100+ test bank accounts (US and Canadian)
- Pre-funded liquidity pools
- Various account behaviors (normal, NSF, slow, etc.)

### Test Accounts

**US Bank Accounts (Chase)**
- Normal: `1234567890` (routing: `021000021`)
- NSF Test: `9999990001`
- Slow Processing: `9999990002`
- Random Returns: `9999990003`

**Canadian Bank Accounts (TD)**
- Normal: `8765432100` (routing: `00012345`)
- NSF Test: `9999990101`
- Slow Processing: `9999990102`

### Running Tests

```bash
# Unit tests
make test

# Integration tests (requires services running)
./gradlew integrationTest

# Load tests
./gradlew gatling
```

## 📚 API Documentation

### Authentication

The API supports multiple authentication methods:

1. **API Keys** (for platforms)
   ```bash
   curl -H "X-API-Key: your_api_key" http://localhost:8000/v1/transfers
   ```

2. **OAuth2** (for fintechs)
   ```bash
   curl -H "Authorization: Bearer your_token" http://localhost:8000/v1/transfers
   ```

3. **mTLS** (for banks)
   ```bash
   curl --cert client.crt --key client.key https://localhost:8443/v1/transfers
   ```

### Quick Examples

**Create a Quote**
```bash
curl -X POST http://localhost:8000/v1/quotes \
  -H "X-API-Key: test_api_key" \
  -H "Content-Type: application/json" \
  -d '{
    "from_currency": "USD",
    "to_currency": "CAD",
    "amount": "1000.00"
  }'
```

**Create a Transfer**
```bash
curl -X POST http://localhost:8000/v1/transfers \
  -H "X-API-Key: test_api_key" \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: unique_key_123" \
  -d '{
    "quote_id": "quote_123",
    "source": {
      "type": "bank_account",
      "routing": "021000021",
      "account": "1234567890"
    },
    "destination": {
      "type": "bank_account",
      "routing": "00012345",
      "account": "8765432100"
    }
  }'
```

## 🔧 Troubleshooting

### Common Issues

1. **Services not starting**
   ```bash
   # Check Docker resources
   docker system df

   # Clean up and retry
   make clean
   make dev
   ```

2. **Database connection issues**
   ```bash
   # Test connection
   make test-connection

   # Reset database
   make db-reset
   ```

3. **Port conflicts**
   ```bash
   # Check what's using ports
   lsof -i :5432  # PostgreSQL
   lsof -i :6379  # Redis
   lsof -i :9092  # Kafka
   ```

4. **Low memory**
   - Increase Docker Desktop memory to 8GB
   - Settings → Resources → Memory

### Getting Help

- Check logs: `make logs` or `make logs-service SERVICE=postgres`
- Health check: `make health`
- Debug info: `make debug`

## 📦 Project Structure

```
apex/
├── docker compose.yml       # All infrastructure services
├── Makefile                # Developer commands
├── README.md              # This file
├── TODO.md                # Development roadmap
├── infrastructure/        # Infrastructure configuration
│   ├── database/         # Database schemas and seeds
│   ├── monitoring/       # Prometheus/Grafana configs
│   ├── localstack/       # LocalStack initialization
│   └── wiremock/        # Mock API mappings
├── services/            # Microservices
│   ├── payment-orchestrator/
│   ├── ledger-service/
│   ├── treasury-service/
│   ├── fx-service/
│   ├── compliance-service/
│   └── fake-banks/     # Test bank simulators
├── scripts/            # Helper scripts
│   ├── wait-for-healthy.sh
│   ├── health-check.sh
│   └── init-localstack.sh
└── docs/              # Documentation
    ├── API.md         # API specification
    ├── TDD.md         # Technical design
    └── PRD.md         # Product requirements
```

## 🤝 Contributing

We welcome contributions! Please see our [Contributing Guide](CONTRIBUTING.md) for details.

### Development Workflow

1. Start local environment: `make dev`
2. Make your changes
3. Run tests: `make test`
4. Check linting: `make lint`
5. Submit PR

### Important Notes

- Always update README.md when adding new features
- Document new environment variables
- Add tests for new functionality
- Update API documentation

## 📝 License

Copyright © 2024 APEX Payment Rail. All rights reserved.

## 🆘 Support

- GitHub Issues: [github.com/apex/payment-rail/issues](https://github.com/apex/payment-rail/issues)
- Documentation: [docs/](./docs/)
- Email: support@apex.com

---

**Built with ❤️ for the future of cross-border payments**