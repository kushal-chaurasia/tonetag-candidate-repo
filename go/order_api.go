package main

// Candidate template: implement OrderAPI.CreateOrder.
//
// Goal: create exactly ONE order per idempotency key, even under retries and simultaneous
// duplicates, and return the same response every time.
//
// Keep the type/method signatures and the Response shape: tests and driver use them.
//
// Request
//   CreateOrder(idempotencyKey string, payload Payload) (Response, error)
//   Payload is {MerchantID, Item, Qty}.
//
// Expected responses
//   201 {"order_id": <string>, "status": "CREATED"}
//       New order created, OR the same key + same payload seen again (replay).
//       A replay must return the identical order_id/body as the first call.
//   400 {"error": <string>}
//       Validation failure: empty idempotency key, empty MerchantID or Item, Qty <= 0.
//       Nothing must be written to the store.
//   422 {"error": <string>}
//       Same idempotency key reused with a DIFFERENT payload. Do not create or change anything.
//   error return (non-nil)
//       The store failed without a response (e.g. crash after write). A later retry with the
//       same key must still result in exactly one order and a 201.
//
// Things to think about (see PROBLEM.md)
//   - Simultaneous duplicates of the same key (goroutines / processes)
//   - Process dying after the order was written but before responding
//   - What if the store has no unique index? (chaos.json: store.unique_index = false)
//   - Read store.go for the store API and the Order struct; Order.IdempotencyKey must be the real key.

import (
	"crypto/rand"
	"encoding/hex"
	"errors"
)

// Response is the HTTP-style result of CreateOrder.
type Response struct {
	Status int
	Body   map[string]string
}

// newID returns a random hex id you may use for order ids.
func newID() string {
	b := make([]byte, 16)
	_, _ = rand.Read(b)
	return hex.EncodeToString(b)
}

// OrderAPI is the order-creation endpoint.
type OrderAPI struct {
	store *OrderStore
}

// NewOrderAPI wires the API to a store.
func NewOrderAPI(store *OrderStore) *OrderAPI {
	return &OrderAPI{store: store}
}

// CreateOrder: TODO (candidate).
func (a *OrderAPI) CreateOrder(idempotencyKey string, payload Payload) (Response, error) {
	return Response{}, errors.New("not implemented")
}
