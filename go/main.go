// Simulates weak-network devices resending the same order 2-3 times, concurrently.
//   go run . [-orders 50]
// Prints how many orders were created vs how many unique orders were sent.

package main

import (
	"flag"
	"fmt"
	"math/rand"
	"sync"
	"time"
)

func main() {
	orders := flag.Int("orders", 50, "number of unique orders to send")
	flag.Parse()

	store := NewOrderStore(nil)
	api := NewOrderAPI(store)
	var (
		mu   sync.Mutex
		wg   sync.WaitGroup
		resp = map[string][]string{}
	)

	send := func(key string, payload Payload) {
		defer wg.Done()
		time.Sleep(time.Duration(rand.Float64() * 0.02 * float64(time.Second)))
		var out string
		r, err := api.CreateOrder(key, payload)
		if err != nil {
			out = "EXC:" + err.Error()
		} else {
			out = fmt.Sprintf("%d %v", r.Status, r.Body)
		}
		mu.Lock()
		resp[key] = append(resp[key], out)
		mu.Unlock()
	}

	for i := 0; i < *orders; i++ {
		key := fmt.Sprintf("dev1-%d", i)
		payload := Payload{MerchantID: "m1", Item: "rice", Qty: i + 1}
		for k := 0; k < 2+rand.Intn(2); k++ {
			wg.Add(1)
			go send(key, payload)
		}
	}
	wg.Wait()

	inconsistent := 0
	for _, outs := range resp {
		seen := map[string]bool{}
		for _, o := range outs {
			seen[o] = true
		}
		if len(seen) > 1 {
			inconsistent++
		}
	}
	fmt.Printf("unique orders sent : %d\n", *orders)
	fmt.Printf("orders in store    : %d   (want %d)\n", store.OrderCount(), *orders)
	fmt.Printf("keys with differing responses: %d   (want 0)\n", inconsistent)
}
