# PRD — APEX (America Payments Exchange)

**"Interac-simple, Stripe-programmable — instant USD↔CAD payouts & payments."**

## 1) Problem & Opportunity

Cross-border USD↔CAD payments are still slow, costly, and closed:

**Consumer & freelancer pain**: Pay $5–$15 and wait hours–days; SMBs eat FX spread and settlement delays.

**Infrastructure gap**: Existing networks (ACH/FedNow in the US; EFT/Interac in Canada) don't interoperate natively and have different governance/clearing rules.

**Incumbent limitations**: Wise/PayPal are apps, not open rails. They're faster/cheaper than banks but not universal at checkout/payroll APIs, and not truly instant for many funding/settlement paths.

**Gap**: An open, API-first rail that gives platforms, employers, and merchants instant USD↔CAD transfers with flat, tiny fees, predictable FX, and built-in compliance.

## 2) Vision & Positioning

APEX = the infrastructure rail for instant US↔Canada value movement:

**Open rail (B2B/BaaS), not a consumer app**: Platforms embed APEX just like they embed Stripe for cards.

**Instant settlement UX** like Interac, but cross-border and programmable via APIs/SDKs.

**Low flat fee** (e.g., $0.25 per transfer) + transparent FX (e.g., mid-market + 15 bps).

**Compliance-ready from day 0** (US FinCEN MSB + state MTL footprint; Canada FINTRAC MSB; PSP oversight).

## 3) Primary Use Cases (MVP wedge)

### Instant payroll & gig payouts
- US employer → Canadian worker and vice versa
- Replace slow wire transfers and expensive same-day ACH

### Marketplace/freelance payouts
- Shopify/Upwork-style sellers/contractors
- Enable instant seller payouts cross-border

### SMB supplier payments
- USD revenues → CAD ops, or CAD → USD vendors
- Eliminate banking delays and FX uncertainty

### Secondary (Phase 2)
- Merchant acceptance (flat-fee checkout alternative)
- Consumer P2P
- Instant refunds

## 4) Users & Jobs To Be Done

### Platforms/Fintechs/Employers
**Job**: "Pay anyone instantly across US/Canada with an API; eliminate FX pain and reconciliation headache."

**Pain points**:
- Complex integration with multiple payment providers
- Unpredictable FX rates and settlement times
- Manual reconciliation across different systems

### Workers/Freelancers
**Job**: "Get paid now, not in days; no predatory 'instant cash-out' fees."

**Pain points**:
- Waiting 3-5 business days for cross-border payments
- High fees for expedited transfers ($15-50)
- Poor FX rates from traditional banks

### SMBs/Merchants
**Job**: "Settle cross-border revenues at low flat fees with predictable FX and immediate availability."

**Pain points**:
- Cash flow delays from slow settlement
- Hidden FX markups eating into margins
- Complex payment reconciliation

## 5) Product Scope (MVP)

### Core Features

**Instant transfers USD↔CAD**
- Target <10s perceived completion
- Funds available to recipient account or APEX wallet

**Funding/Settlement Paths**
- ACH/FedNow (US), EFT/Interac (CA)
- Pooled accounts on both sides to provide instant credit
- Deferred net rebalancing

**FX Quotes & Locking**
- Real-time quote with 2–5 min lock
- Transparent markup (mid-market + 15 bps)

**APIs/SDKs**
- `/quotes`, `/transfers`, `/payouts`, `/refunds`
- Webhooks, idempotency, OAuth scopes
- Developer-friendly documentation

**Compliance baked-in**
- KYC/KYB, sanctions screening, AML monitoring
- Travel history/velocity checks
- US FinCEN MSB registration + state MTLs
- Canada FINTRAC MSB; future PSP registration

**Ops & Risk**
- Reconciliation dashboard
- Liquidity thresholds/alerts
- Automated return handling (ACH/EFT)
- Incident playbooks

### Explicit Non-Goals (MVP)
- Card acquiring, BNPL, lending
- Crypto speculation
- Consumer app/social feed

## 6) Success Metrics

### Reliability & Speed
- **95% transfers <10s** end-to-end (UX-perceived)
- **99.9% API uptime**
- **0 liquidity outages** (auto-rebalance keeps pools ≥ target)

### Cost & Value
- **Avg cost/transfer ≤ $0.25 + 0.15% FX**, ≥ 70% cheaper vs traditional routes for <$1k
- **Instant refunds**: credit availability for supported paths

### Adoption
- **Quarter 1 post-MVP**: 5 live platforms, 10k MAU
- **Year 1**: 30 platforms, 150k MAU, $500M TPV
- **Churn < 2% monthly**

### Risk
- **Fraud loss < 8 bps**
- **ACH/EFT return loss < 15 bps**

## 7) Competitive Landscape

### Traditional Banks
- **Wires/ACH/EFT**: slow/expensive, poor APIs/interop
- **Weaknesses**: Legacy infrastructure, high fees
- **Our advantage**: API-first, instant, flat-fee

### Consumer Remittance Apps
- **Wise/PayPal/Remitly**: consumer remittance apps; not open rails; fees %-based; speed varies
- **Weaknesses**: Not B2B focused, limited API capabilities
- **Our advantage**: Infrastructure-first, programmable

### Card Networks
- **Visa/Mastercard**: fast but 2–3% + $0.30; cross-border fees/chargebacks
- **Weaknesses**: High interchange fees, chargeback risk
- **Our advantage**: Flat fee, account-to-account

**APEX wins by being API-first, instant, flat-fee, cross-border, with unified ledger & reconciliation.**

## 8) Launch Plan

### Phase 0 (Reg & Banking)
- **US**: FinCEN MSB + start with 10–15 key state MTLs
- **CA**: FINTRAC MSB
- **Banking**: Sign sponsor banks (US + CA)

### Phase 1 (Closed Beta, 90–120 days)
- **Infrastructure**: Liquidity pools live (US & CA), instant internal ledgering, batch rebalancing
- **Pilots**: 2 payrolls + 2 marketplaces; volumes capped; tight SLOs

### Phase 2 (Public API, 90 days)
- **Features**: Add merchant payout/instant refund APIs, FX hedging, dashboard, webhooks
- **SLA**: 99.9% uptime commitment

### Phase 3 (Scale)
- **Expansion**: More states, risk automation, direct FedNow/FIs, Interac integrations where possible
- **Recovery**: RTO < 30m, RPO < 5m

## 9) Risks & Mitigations

### Licensing pace (US states)
- **Risk**: Slow state approval processes
- **Mitigation**: Start with largest-pop states + sponsor coverage; parallel file others

### Liquidity risk
- **Risk**: Pool imbalances, FX volatility
- **Mitigation**: Pool monitors, predictive balancing, FX provider SLAs; autosuspend flows when below thresholds

### ACH/EFT returns
- **Risk**: Insufficient funds, account closures
- **Mitigation**: Fund-availability tiers by risk; velocity limits; delayed availability on risky pulls

### Fraud/AML
- **Risk**: Financial crime, regulatory violations
- **Mitigation**: Device fingerprinting, sanctions/PEP, behavioral scoring, case management

## 10) Product Requirements Detail

### API Design Principles
- **RESTful**: Standard HTTP methods and status codes
- **Idempotent**: All POST operations support idempotency keys
- **Consistent**: Uniform error handling and response formats
- **Secure**: OAuth2 with scoped permissions

### Error Handling
- **Standard codes**: `insufficient_liquidity`, `kyc_required`, `limit_exceeded`, `quote_expired`
- **Detailed messages**: Clear error descriptions for debugging
- **Retry guidance**: Indicate when operations can be retried

### Webhook Design
- **Reliable delivery**: Exponential backoff, 72h retry window
- **Secure**: HMAC signatures for payload verification
- **Filtered**: Subscribe to specific event types only

### Dashboard Requirements
- **Real-time monitoring**: Transfer status, liquidity levels, error rates
- **Historical reporting**: Volume trends, success rates, reconciliation
- **Alerting**: Configurable thresholds for operational metrics

## 11) Business Model

### Revenue Streams
- **Transaction fees**: $0.25 flat fee per transfer
- **FX markup**: 15 bps on currency conversion
- **Premium features**: Priority support, enhanced APIs

### Unit Economics
- **Gross margin**: ~85% (after payment processing costs)
- **CAC**: Target <$50 per platform (B2B sales)
- **LTV**: $10k+ per platform (based on volume projections)

### Pricing Strategy
- **Transparent**: No hidden fees, clear cost structure
- **Competitive**: 70%+ cheaper than traditional alternatives
- **Scalable**: Volume discounts for large customers

## 12) Go-to-Market Strategy

### Target Customers (Priority Order)
1. **Payroll platforms**: ADP competitors, regional providers
2. **Gig economy platforms**: Uber/DoorDash equivalents
3. **B2B marketplaces**: Alibaba-style platforms
4. **Cross-border SMBs**: High transaction volume businesses

### Sales Strategy
- **Direct sales**: Enterprise sales team for large platforms
- **Self-serve**: API documentation and onboarding for smaller customers
- **Partner channel**: Integration partnerships with fintech enablers

### Marketing Strategy
- **Developer-first**: Technical content, open-source tools
- **Industry events**: Fintech conferences, payment summits
- **Case studies**: Success stories from early adopters