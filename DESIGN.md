# Design notes

## Build: decisions and trade-offs
- Idempotency key: where it comes from, scope, lifetime
- Concurrency approach and why
- What happens if the process dies mid-request
- What I did not build, and why

## Failure we introduced
- What I saw:
- Cause:
- Fix:
- How I would detect it in production:

## Design: voice ordering backend for 1M devices
Audio stream → ... → distributor receives the order → confirmation to merchant

### Components / flow
(ASCII diagram)

### Failure at each step
| Step | What fails | What happens | Merchant hears |
|------|------------|--------------|----------------|

### Delivery guarantees and status tracking

### Numbers (QPS, connections, storage, cost per million requests)

### Where an LLM fits and how wrong answers are controlled
