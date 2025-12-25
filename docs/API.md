# APEX API Documentation

**Base URL**: `https://api.apex.com/v1`

**Authentication**: OAuth2 Client Credentials Flow

## Authentication

### OAuth2 Setup
```http
POST /oauth/token
Content-Type: application/x-www-form-urlencoded

grant_type=client_credentials&client_id={your_client_id}&client_secret={your_client_secret}&scope=payments
```

**Response:**
```json
{
  "access_token": "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9...",
  "token_type": "Bearer",
  "expires_in": 3600,
  "scope": "payments"
}
```

### Authorization Header
```http
Authorization: Bearer {access_token}
```

## Core Endpoints

### 1. Create Quote

Generate an FX quote with rate lock for USD↔CAD transfers.

```http
POST /v1/quotes
Content-Type: application/json
Idempotency-Key: {unique_key}

{
  "fromCurrency": "USD",
  "toCurrency": "CAD",
  "amount": "100.00"
}
```

**Response (201 Created):**
```json
{
  "id": "q_abc123",
  "fromCurrency": "USD",
  "toCurrency": "CAD",
  "amount": "100.00",
  "rate": "1.3456",
  "markupBps": 15,
  "fee": "0.25",
  "receiveAmount": "134.31",
  "expiresAt": "2025-09-24T07:11:00Z",
  "createdAt": "2025-09-24T07:06:00Z"
}
```

### 2. Create Transfer

Execute an instant USD↔CAD transfer using a valid quote.

```http
POST /v1/transfers
Content-Type: application/json
Idempotency-Key: {unique_key}

{
  "quoteId": "q_abc123",
  "source": {
    "type": "platform_balance",
    "accountId": "acct_src_123"
  },
  "destination": {
    "type": "bank_account",
    "country": "CA",
    "routing": "000123456",
    "account": "987654321",
    "accountHolderName": "John Doe"
  },
  "metadata": {
    "invoiceId": "INV-1001",
    "description": "Freelancer payment"
  }
}
```

**Response (201 Created):**
```json
{
  "id": "tr_789xyz",
  "status": "posted",
  "quoteId": "q_abc123",
  "amount": "100.00",
  "fromCurrency": "USD",
  "toCurrency": "CAD",
  "receiveAmount": "134.31",
  "fee": "0.25",
  "postedAt": "2025-09-24T07:06:15Z",
  "estimatedArrival": "2025-09-24T07:06:20Z",
  "metadata": {
    "invoiceId": "INV-1001",
    "description": "Freelancer payment"
  }
}
```

### 3. Get Transfer Status

Retrieve the current status of a transfer.

```http
GET /v1/transfers/{transfer_id}
```

**Response (200 OK):**
```json
{
  "id": "tr_789xyz",
  "status": "completed",
  "amount": "100.00",
  "fromCurrency": "USD",
  "toCurrency": "CAD",
  "receiveAmount": "134.31",
  "fee": "0.25",
  "createdAt": "2025-09-24T07:06:00Z",
  "postedAt": "2025-09-24T07:06:15Z",
  "completedAt": "2025-09-24T07:06:18Z",
  "metadata": {
    "invoiceId": "INV-1001",
    "description": "Freelancer payment"
  }
}
```

### 4. Create Payout

Push funds to an external bank account or wallet.

```http
POST /v1/payouts
Content-Type: application/json
Idempotency-Key: {unique_key}

{
  "amount": "134.31",
  "currency": "CAD",
  "destination": {
    "type": "bank_account",
    "country": "CA",
    "routing": "000123456",
    "account": "987654321",
    "accountHolderName": "John Doe"
  },
  "metadata": {
    "purpose": "salary_payment"
  }
}
```

**Response (201 Created):**
```json
{
  "id": "po_456def",
  "status": "processing",
  "amount": "134.31",
  "currency": "CAD",
  "fee": "0.25",
  "estimatedArrival": "2025-09-24T07:16:00Z",
  "createdAt": "2025-09-24T07:06:30Z"
}
```

### 5. Create Refund

Reverse a completed transfer by creating a compensating transaction.

```http
POST /v1/refunds
Content-Type: application/json
Idempotency-Key: {unique_key}

{
  "transferId": "tr_789xyz",
  "amount": "100.00",
  "reason": "customer_request",
  "metadata": {
    "supportTicket": "TKT-5678"
  }
}
```

**Response (201 Created):**
```json
{
  "id": "rf_321ghi",
  "transferId": "tr_789xyz",
  "status": "posted",
  "amount": "100.00",
  "currency": "USD",
  "fee": "0.25",
  "reason": "customer_request",
  "postedAt": "2025-09-24T07:10:00Z",
  "estimatedArrival": "2025-09-24T07:10:05Z"
}
```

## Transfer Status Values

| Status | Description |
|--------|-------------|
| `created` | Transfer initiated but not yet processed |
| `authorized` | Passed compliance checks, ready for posting |
| `posted` | Funds moved internally, recipient will receive shortly |
| `completed` | Funds successfully delivered to recipient |
| `failed` | Transfer failed (see error_code for details) |
| `reversed` | Transfer was reversed/refunded |

## Error Handling

All errors follow RFC 7807 Problem Details format:

```json
{
  "type": "https://docs.apex.com/errors/insufficient_liquidity",
  "title": "Insufficient Liquidity",
  "status": 400,
  "detail": "Not enough CAD liquidity to process this transfer",
  "instance": "/v1/transfers",
  "code": "insufficient_liquidity"
}
```

### Common Error Codes

| Code | Description | Retry |
|------|-------------|-------|
| `insufficient_liquidity` | Not enough funds in liquidity pool | Yes, after delay |
| `kyc_required` | Account needs KYC verification | No |
| `limit_exceeded` | Transfer exceeds daily/monthly limits | No |
| `quote_expired` | FX quote has expired | No, create new quote |
| `invalid_account` | Bank account details are invalid | No |
| `sanctions_hit` | Recipient on sanctions list | No |

## Webhooks

### Webhook Subscriptions

```http
POST /v1/webhooks/subscriptions
Content-Type: application/json

{
  "url": "https://your-app.com/webhooks/apex",
  "events": ["transfer.posted", "transfer.completed", "transfer.failed"],
  "secret": "whsec_your_webhook_secret"
}
```

### Webhook Events

#### transfer.posted
```json
{
  "id": "evt_abc123",
  "type": "transfer.posted",
  "createdAt": "2025-09-24T07:06:15Z",
  "data": {
    "transferId": "tr_789xyz",
    "amount": "100.00",
    "fromCurrency": "USD",
    "toCurrency": "CAD",
    "receiveAmount": "134.31"
  }
}
```

#### transfer.completed
```json
{
  "id": "evt_def456",
  "type": "transfer.completed",
  "createdAt": "2025-09-24T07:06:18Z",
  "data": {
    "transferId": "tr_789xyz",
    "completedAt": "2025-09-24T07:06:18Z"
  }
}
```

#### transfer.failed
```json
{
  "id": "evt_ghi789",
  "type": "transfer.failed",
  "createdAt": "2025-09-24T07:06:25Z",
  "data": {
    "transferId": "tr_789xyz",
    "errorCode": "invalid_account",
    "errorMessage": "Bank account routing number is invalid"
  }
}
```

### Webhook Security

Verify webhook signatures using HMAC-SHA256:

```javascript
const crypto = require('crypto');

function verifyWebhookSignature(payload, signature, secret) {
  const expectedSignature = crypto
    .createHmac('sha256', secret)
    .update(payload)
    .digest('hex');

  return crypto.timingSafeEqual(
    Buffer.from(signature, 'hex'),
    Buffer.from(expectedSignature, 'hex')
  );
}
```

## Rate Limits

| Endpoint | Limit | Window |
|----------|-------|--------|
| `/quotes` | 100 requests | 1 minute |
| `/transfers` | 50 requests | 1 minute |
| `/payouts` | 50 requests | 1 minute |
| All others | 200 requests | 1 minute |

Rate limit headers:
```http
X-RateLimit-Limit: 100
X-RateLimit-Remaining: 87
X-RateLimit-Reset: 1642608000
```

## Idempotency

All POST endpoints support idempotency via the `Idempotency-Key` header:

```http
Idempotency-Key: client_request_12345
```

- Keys must be unique per client
- Keys are stored for 24 hours
- Repeated requests with same key return original response

## Environments

### Sandbox
- **Base URL**: `https://api.sandbox.apex.com/v1`
- **Purpose**: Testing and integration
- **Features**: Fake bank simulator, deterministic responses

### Production
- **Base URL**: `https://api.apex.com/v1`
- **Purpose**: Live transactions
- **Features**: Real bank connections, actual money movement

## SDKs

### Node.js
```bash
npm install @apex/node-sdk
```

```javascript
const Apex = require('@apex/node-sdk');
const apex = new Apex('your_api_key');

const quote = await apex.quotes.create({
  fromCurrency: 'USD',
  toCurrency: 'CAD',
  amount: '100.00'
});

const transfer = await apex.transfers.create({
  quoteId: quote.id,
  source: { type: 'platform_balance', accountId: 'acct_123' },
  destination: {
    type: 'bank_account',
    country: 'CA',
    routing: '000123456',
    account: '987654321'
  }
});
```

### Python
```bash
pip install apex-python
```

```python
import apex

client = apex.Client('your_api_key')

quote = client.quotes.create(
    from_currency='USD',
    to_currency='CAD',
    amount='100.00'
)

transfer = client.transfers.create(
    quote_id=quote.id,
    source={'type': 'platform_balance', 'account_id': 'acct_123'},
    destination={
        'type': 'bank_account',
        'country': 'CA',
        'routing': '000123456',
        'account': '987654321'
    }
)
```

## Testing

### Test Scenarios

Use specific amounts to trigger test behaviors:

| Amount | Behavior |
|--------|----------|
| `100.01` | Success (fast path) |
| `100.02` | Success (slow path, 5s delay) |
| `100.03` | Insufficient liquidity error |
| `100.04` | KYC required error |
| `100.05` | Sanctions hit error |

### Test Accounts

Sandbox routing numbers for testing:

| Country | Routing | Behavior |
|---------|---------|----------|
| US | `110000000` | Success |
| US | `110000001` | ACH return (NSF) |
| CA | `000000000` | Success |
| CA | `000000001` | EFT return (Account closed) |