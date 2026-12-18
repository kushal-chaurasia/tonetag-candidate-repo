# Duplicate voice orders

**Time:** 45 min build, then 45 min design. AI tools are encouraged; you will be asked to explain and change your code.
Language: Go, Java or Python (`go/`, `java/`, `python/`).

## Context
On a weak network a soundbox resends the same voice order two or three times, sometimes simultaneously.

## Build
Implement the order API (see the stub; keep signatures) so that it creates **exactly one order per request**,
even under retries or simultaneous duplicates, and **returns the same response each time**.
Think about: validation, an idempotency key reused with a different payload, and what happens if the process dies
between writing the order and responding. The mock store is in `store`; read it before you start.

Run the tests for a safety net and the driver to see duplicates created. `chaos.json` controls store behaviour and may change while you work.

## Design (second half)
The end-to-end voice ordering backend for 1M devices: from audio stream to the distributor receiving the order,
including confirmation to the merchant and failure at each step.

## Optional
Use an LLM to extract intent and quantity from a transcript as structured output, or expose the service as an MCP tool.
