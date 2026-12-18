# Benchmarks: FastAPI vs Spring Boot

`compare.py` sends the same `POST /predict/risk` requests to both services and prints p50/p95/p99 latency and
throughput. Standard library only (no installs).

```bash
# both stacks running: FastAPI on :8080, Spring on :8081, and the test user must exist in the shared database
python3 benchmarks/compare.py --requests 300 --concurrency 20
```

Two scenarios per service:

- **miss**: every request has different vitals, so Redis never has the answer and the full path runs.
  FastAPI runs the model itself. Spring calls the same Python model over HTTP, so it cannot be faster here;
  the number shows the cost of the extra hop.
- **hit**: one identical request repeated, served from Redis. This measures the web layer and cache only.

Notes for reading the results honestly:

- One laptop runs the client, both services, MySQL and Redis, so absolute numbers are only useful for comparison.
- The Python container runs with `--reload` (development mode), which makes it slower than a production setup.
- Each request opens a new connection (no keep-alive), the same for both services.
- Every `miss` request saves a prediction row. Note `SELECT MAX(id) FROM predictions` before the run and
  delete the rows above it afterwards.
