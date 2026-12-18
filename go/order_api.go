package main

// TODO (candidate): create exactly ONE order per idempotency key, even under retries and
// simultaneous duplicates, and return the same response every time.
//
// Keep the type/method signatures and the Response shape: tests and driver use them.
// Requests: CreateOrder(idempotencyKey string, payload Payload) (Response, error)
//   Payload is {MerchantID, Item, Qty}. Qty must be a positive integer.
// Response: Status (HTTP-style int) and Body (map[string]string).
//   Success: 201 {"order_id", "status": "CREATED"}
//   Validation: 400 {"error": ...}; key reused with different payload: 422 {"error": ...}
// An error return means the call failed without a response (e.g. the store crashed).

import (
	"crypto/rand"
	"encoding/hex"
	"time"
)

// Response is the HTTP-style result of CreateOrder.
type Response struct {
	Status int
	Body   map[string]string
}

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

// CreateOrder is the naive starter: every call creates a new order. This is the bug to fix.
func (a *OrderAPI) CreateOrder(idempotencyKey string, payload Payload) (Response, error) {
	order := Order{
		OrderID:        newID(),
		IdempotencyKey: newID(),
		Payload:        payload,
		CreatedAt:      float64(time.Now().UnixNano()) / 1e9,
	}
	if err := a.store.InsertOrder(order); err != nil {
		return Response{}, err
	}
	return Response{Status: 201, Body: map[string]string{"order_id": order.OrderID, "status": "CREATED"}}, nil
}
