# Duplicate Voice Orders: Build and Design Exercise

90 minutes: 45 min build, 45 min design. **AI tools are allowed and encouraged.**
You will be asked to explain your code, change it live, and handle a failure the interviewer introduces.
Read [PROBLEM.md](PROBLEM.md) first.

## Setup (pick ONE language: Go, Java or Python)
Clone this repo, then work inside one language folder. Ignore the other two.

| Language | Tests | Driver (shows duplicates being created) |
|----------|-------|------------------------------------------|
| Python 3.10+ | `cd python && python3 -m unittest -v` | `python3 driver.py` |
| Go 1.21+ | `cd go && go test ./...` | `go run .` |
| Java 17+ | `cd java && make test` | `make run` |

The tests fail at first. That is expected: they are your safety net, not the grade.

## What to edit
- **Edit:** the order API file (`python/order_api.py`, `go/order_api.go`, `java/OrderAPI.java`) and add your own tests.
- **Do not edit:** the store, `chaos.*` and `driver`/`Main` files, or `chaos.json`. The interviewer will change `chaos.json` during the session to simulate failures.
- Keep the class, method and `Response` signatures: the tests and driver depend on them.

## Design half
Write your notes, diagrams (ASCII is fine) and numbers in [DESIGN.md](DESIGN.md). You can use it as a talking aid.

## During the session
- Share your screen. Say what you are asking the AI and why.
- Commit as you go.
- Be ready to explain every line, including AI-generated ones.

## Submitting
Push your work to the repo the interviewer gave you (a private repo or your private fork). Do not make it public.
