package main

import (
	"encoding/json"
	"os"
	"path/filepath"
	"reflect"
	"sync"
	"testing"
)

var defaults02 = map[string]any{
	"store.latency_ms": 20, "store.unique_index": true, "store.crash_after_write": false,
}

var testPayload = Payload{MerchantID: "m1", Item: "rice", Qty: 2}

type outcome struct {
	resp Response
	err  error
}

type env struct {
	chaos *Chaos
	store *OrderStore
	api   *OrderAPI
}

func newEnv(t *testing.T) *env {
	t.Helper()
	data, err := json.Marshal(defaults02)
	if err != nil {
		t.Fatal(err)
	}
	path := filepath.Join(t.TempDir(), "chaos.json")
	if err := os.WriteFile(path, data, 0o644); err != nil {
		t.Fatal(err)
	}
	c := NewChaos(path)
	store := NewOrderStore(c)
	return &env{chaos: c, store: store, api: NewOrderAPI(store)}
}

func mustSet(t *testing.T, c *Chaos, key string, value any) {
	t.Helper()
	if err := c.Set(key, value); err != nil {
		t.Fatal(err)
	}
}

// blast fires n concurrent CreateOrder calls with the same key and payload.
func blast(api *OrderAPI, key string, payload Payload, n int) []outcome {
	out := make([]outcome, n)
	var wg sync.WaitGroup
	for i := 0; i < n; i++ {
		wg.Add(1)
		go func(i int) {
			defer wg.Done()
			r, err := api.CreateOrder(key, payload)
			out[i] = outcome{resp: r, err: err}
		}(i)
	}
	wg.Wait()
	return out
}

func TestCreatesOrder(t *testing.T) {
	e := newEnv(t)
	r, err := e.api.CreateOrder("k1", testPayload)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if r.Status != 201 {
		t.Errorf("status = %d, want 201", r.Status)
	}
	if r.Body["order_id"] == "" {
		t.Errorf("body has no order_id: %v", r.Body)
	}
	if got := e.store.OrderCount(); got != 1 {
		t.Errorf("order count = %d, want 1", got)
	}
}

func TestSequentialRetriesReturnSameResponse(t *testing.T) {
	e := newEnv(t)
	var rs []Response
	for i := 0; i < 3; i++ {
		r, err := e.api.CreateOrder("k1", testPayload)
		if err != nil {
			t.Fatalf("unexpected error: %v", err)
		}
		rs = append(rs, r)
	}
	if got := e.store.OrderCount(); got != 1 {
		t.Errorf("order count = %d, want 1", got)
	}
	for i, r := range rs {
		if !reflect.DeepEqual(r, rs[0]) {
			t.Errorf("response %d = %v, want %v", i, r, rs[0])
		}
	}
}

func TestConcurrentDuplicatesCreateOneOrder(t *testing.T) {
	e := newEnv(t)
	outs := blast(e.api, "k1", testPayload, 30)
	if got := e.store.OrderCount(); got != 1 {
		t.Errorf("order count = %d, want 1", got)
	}
	for i, o := range outs {
		if o.err != nil {
			t.Errorf("call %d returned error: %v", i, o.err)
		}
	}
	for i, o := range outs {
		if !reflect.DeepEqual(o.resp, outs[0].resp) {
			t.Errorf("call %d response = %v, want %v", i, o.resp, outs[0].resp)
		}
	}
}

func TestDistinctKeysCreateDistinctOrders(t *testing.T) {
	e := newEnv(t)
	a, errA := e.api.CreateOrder("k1", testPayload)
	b, errB := e.api.CreateOrder("k2", testPayload)
	if errA != nil || errB != nil {
		t.Fatalf("unexpected errors: %v, %v", errA, errB)
	}
	if a.Body["order_id"] == b.Body["order_id"] {
		t.Errorf("both orders share order_id %q", a.Body["order_id"])
	}
	if got := e.store.OrderCount(); got != 2 {
		t.Errorf("order count = %d, want 2", got)
	}
}

func TestSameKeyDifferentPayloadRejected(t *testing.T) {
	e := newEnv(t)
	if _, err := e.api.CreateOrder("k1", testPayload); err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	changed := testPayload
	changed.Qty = 99
	r, err := e.api.CreateOrder("k1", changed)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if r.Status != 422 {
		t.Errorf("status = %d, want 422", r.Status)
	}
	if got := e.store.OrderCount(); got != 1 {
		t.Errorf("order count = %d, want 1", got)
	}
}

func TestValidation(t *testing.T) {
	e := newEnv(t)
	r, err := e.api.CreateOrder("", testPayload)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if r.Status != 400 {
		t.Errorf("empty key: status = %d, want 400", r.Status)
	}
	bad := testPayload
	bad.Qty = 0
	r, err = e.api.CreateOrder("k1", bad)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if r.Status != 400 {
		t.Errorf("qty 0: status = %d, want 400", r.Status)
	}
	if got := e.store.OrderCount(); got != 0 {
		t.Errorf("order count = %d, want 0", got)
	}
}

func TestCrashAfterWriteThenRetryIsStillOneOrder(t *testing.T) {
	e := newEnv(t)
	mustSet(t, e.chaos, "store.crash_after_write", true)
	// The first attempt persists the row, then "crashes" before responding.
	_, _ = e.api.CreateOrder("k1", testPayload)
	mustSet(t, e.chaos, "store.crash_after_write", false)
	r, err := e.api.CreateOrder("k1", testPayload)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	if r.Status != 201 {
		t.Errorf("status = %d, want 201", r.Status)
	}
	if got := e.store.OrderCount(); got != 1 {
		t.Errorf("order count = %d, want 1", got)
	}
}

// Failure we introduce: the unique index was dropped in a migration.
func TestConcurrentDuplicatesWithoutUniqueIndex(t *testing.T) {
	e := newEnv(t)
	mustSet(t, e.chaos, "store.unique_index", false)
	outs := blast(e.api, "k1", testPayload, 30)
	if got := e.store.OrderCount(); got != 1 {
		t.Errorf("order count = %d, want 1", got)
	}
	for i, o := range outs {
		if !reflect.DeepEqual(o.resp, outs[0].resp) || o.err != outs[0].err {
			t.Errorf("call %d = (%v, %v), want (%v, %v)", i, o.resp, o.err, outs[0].resp, outs[0].err)
		}
	}
}
