package main

// Mock order database. Behaviour is driven by chaos.json. Do not modify during the interview.
//
// InsertOrder enforces a UNIQUE constraint on Order.IdempotencyKey (like a DB unique index)
// unless chaos "store.unique_index" is false.
// If chaos "store.crash_after_write" is true, InsertOrder persists the row and then returns
// ErrCrash, as if the process died before it could respond.

import (
	"errors"
	"fmt"
	"sync"
	"time"
)

// ErrDuplicateKey is returned (wrapped) by InsertOrder when the idempotency key already exists.
var ErrDuplicateKey = errors.New("duplicate idempotency key")

// ErrCrash is returned by InsertOrder after the write when crash_after_write is set.
var ErrCrash = errors.New("process died after write")

// Payload is the request body: {"merchant_id", "item", "qty"}.
type Payload struct {
	MerchantID string `json:"merchant_id"`
	Item       string `json:"item"`
	Qty        int    `json:"qty"`
}

// Order is a row in the orders table.
type Order struct {
	OrderID        string
	IdempotencyKey string
	Fingerprint    string
	Payload        Payload
	CreatedAt      float64
}

// OrderStore is the mock database.
type OrderStore struct {
	chaos  *Chaos
	mu     sync.Mutex
	orders []Order
}

// NewOrderStore builds the store. A nil chaos uses the default chaos.json.
func NewOrderStore(chaos *Chaos) *OrderStore {
	if chaos == nil {
		chaos = NewChaos("")
	}
	return &OrderStore{chaos: chaos}
}

func (s *OrderStore) latency() {
	time.Sleep(time.Duration(s.chaos.Float("store.latency_ms", 10) * float64(time.Millisecond)))
}

// GetOrderByKey returns a copy of the order with this idempotency key, or nil.
func (s *OrderStore) GetOrderByKey(key string) *Order {
	s.latency()
	s.mu.Lock()
	defer s.mu.Unlock()
	for i := range s.orders {
		if s.orders[i].IdempotencyKey == key {
			o := s.orders[i]
			return &o
		}
	}
	return nil
}

// InsertOrder stores a copy of order. Returns an error wrapping ErrDuplicateKey when the
// unique index is enforced and the key exists. With crash_after_write it returns ErrCrash
// after the row is persisted.
func (s *OrderStore) InsertOrder(order Order) error {
	s.latency()
	err := func() error {
		s.mu.Lock()
		defer s.mu.Unlock()
		if s.chaos.Bool("store.unique_index", true) {
			for _, o := range s.orders {
				if o.IdempotencyKey == order.IdempotencyKey {
					return fmt.Errorf("%w: %s", ErrDuplicateKey, order.IdempotencyKey)
				}
			}
		}
		s.orders = append(s.orders, order)
		return nil
	}()
	if err != nil {
		return err
	}
	if s.chaos.Bool("store.crash_after_write", false) {
		return ErrCrash
	}
	return nil
}

// OrderCount returns the number of persisted orders.
func (s *OrderStore) OrderCount() int {
	s.mu.Lock()
	defer s.mu.Unlock()
	return len(s.orders)
}
