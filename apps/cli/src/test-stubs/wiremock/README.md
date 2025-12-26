# WireMock Test Stubs

These WireMock stubs mock external API providers during integration testing.

## Purpose

APEX integrates with external providers (FX, Compliance). In testing, we use WireMock to simulate their APIs without making real calls.

## Available Stubs

### FX Provider Stubs
- `fx-wise-rates.json` - Wise exchange rate API
- `fx-wise-quote.json` - Wise quote creation API
- `fx-currencycloud-rates.json` - CurrencyCloud rate API
- `fx-health.json` - FX provider health check

### Compliance Provider Stubs
- `compliance-screen.json` - Sanctions screening API

## Usage

### With Docker
```bash
docker run -p 8089:8080 wiremock/wiremock \
  --root-dir=/stubs \
  -v $(pwd)/apps/cli/src/test-stubs/wiremock:/stubs
```

### In CLI Tests
The CLI test suite can start WireMock programmatically or use these stubs with an existing WireMock instance.

## Adding New Stubs

1. Create a new JSON file in `mappings/`
2. Add any static response files in `__files/`
3. Document the stub in this README

## WireMock Syntax

See [WireMock Stubbing](https://wiremock.org/docs/stubbing/) for mapping syntax.

