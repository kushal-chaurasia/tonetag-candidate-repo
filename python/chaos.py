"""Live failure-injection knobs. Re-read from chaos.json on every call.
Interviewer edits ../chaos.json while the candidate's code is running.
Do not modify this file during the interview."""
import json, os, threading

_lock = threading.Lock()


class Chaos:
    def __init__(self, path=None):
        here = os.path.dirname(os.path.abspath(__file__))
        self.path = path or os.environ.get("CHAOS_FILE") or os.path.join(here, "..", "chaos.json")

    def _load(self):
        try:
            with open(self.path) as f:
                return json.load(f)
        except (FileNotFoundError, json.JSONDecodeError):
            return {}

    def get(self, key, default=0):
        return self._load().get(key, default)

    def set(self, key, value):
        with _lock:
            data = self._load()
            data[key] = value
            tmp = self.path + ".tmp"
            with open(tmp, "w") as f:
                json.dump(data, f, indent=2)
            os.replace(tmp, self.path)
