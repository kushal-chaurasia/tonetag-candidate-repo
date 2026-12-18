package main

// Live failure-injection knobs. Re-read from chaos.json on every call.
// Interviewer edits ../chaos.json while the candidate's code is running.
// Do not modify this file during the interview.

import (
	"encoding/json"
	"os"
	"path/filepath"
	"runtime"
	"sync"
)

var chaosWriteMu sync.Mutex

// Chaos reads flat "dotted.key": value pairs from a JSON file.
type Chaos struct {
	path string
}

// NewChaos uses path if non-empty, else the CHAOS_FILE env var, else ../chaos.json
// relative to this source directory.
func NewChaos(path string) *Chaos {
	if path == "" {
		path = os.Getenv("CHAOS_FILE")
	}
	if path == "" {
		_, here, _, _ := runtime.Caller(0)
		path = filepath.Join(filepath.Dir(here), "..", "chaos.json")
	}
	return &Chaos{path: path}
}

// load returns an empty map when the file is missing or not valid JSON.
func (c *Chaos) load() map[string]any {
	data, err := os.ReadFile(c.path)
	if err != nil {
		return map[string]any{}
	}
	var m map[string]any
	if err := json.Unmarshal(data, &m); err != nil || m == nil {
		return map[string]any{}
	}
	return m
}

// Get returns the raw value for key, or def when the key is absent.
func (c *Chaos) Get(key string, def any) any {
	if v, ok := c.load()[key]; ok {
		return v
	}
	return def
}

// Float returns the numeric value for key, or def when absent or not a number.
func (c *Chaos) Float(key string, def float64) float64 {
	if v, ok := c.load()[key].(float64); ok {
		return v
	}
	return def
}

// Bool returns the boolean value for key, or def when absent or not a bool.
func (c *Chaos) Bool(key string, def bool) bool {
	if v, ok := c.load()[key].(bool); ok {
		return v
	}
	return def
}

// Set writes key=value into the file atomically (temp file + rename).
func (c *Chaos) Set(key string, value any) error {
	chaosWriteMu.Lock()
	defer chaosWriteMu.Unlock()
	data := c.load()
	data[key] = value
	out, err := json.MarshalIndent(data, "", "  ")
	if err != nil {
		return err
	}
	tmp := c.path + ".tmp"
	if err := os.WriteFile(tmp, out, 0o644); err != nil {
		return err
	}
	return os.Rename(tmp, c.path)
}
