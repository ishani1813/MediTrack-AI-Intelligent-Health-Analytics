#!/usr/bin/env python3
"""
Fair latency comparison of POST /predict/risk: FastAPI (port 8080) vs Spring Boot (port 8081).

Two scenarios per service, using the SAME requests for both:
  miss  every request has different vitals, so it is a Redis cache miss and runs the full path
        (FastAPI: model + DB write. Spring: Spring -> Python model + DB write).
  hit   one identical request repeated, so it is served from Redis.
Standard library only. Needs both services running and a user that exists in both (same database).

Every 'miss' request saves a prediction row. Clean up afterwards (the script prints the SQL).
"""
import argparse, json, random, statistics, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor


def call(url, body, token=None, timeout=60):
    data = json.dumps(body).encode()
    req = urllib.request.Request(url, data=data, method="POST")
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", f"Bearer {token}")
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            payload = json.loads(resp.read())
            status = resp.status
    except urllib.error.HTTPError as e:
        payload, status = {}, e.code
    except Exception:
        payload, status = {}, 0
    return status, payload, (time.perf_counter() - t0) * 1000


def login(base, email, password):
    status, payload, _ = call(f"{base}/auth/login", {"email": email, "password": password})
    if status != 200:
        raise SystemExit(f"Login failed on {base} (status {status}). Is the service running and the user present?")
    return payload["access_token"]


def make_requests(patient_id, n, seed):
    rnd = random.Random(seed)
    out = []
    for i in range(n):
        out.append({
            "patient_id": patient_id,
            "age": rnd.randint(25, 85),
            "blood_pressure_systolic": rnd.randint(100, 190),
            "blood_pressure_diastolic": rnd.randint(60, 120),
            "heart_rate": rnd.randint(50, 120),
            "blood_glucose": round(70 + rnd.random() * 150 + i * 1e-4, 4),  # i makes every request unique
            "bmi": round(18 + rnd.random() * 20, 2),
            "cholesterol_total": rnd.randint(150, 300),
            "cholesterol_hdl": rnd.randint(30, 80),
            "cholesterol_ldl": rnd.randint(70, 200),
            "hemoglobin": round(10 + rnd.random() * 6, 1),
            "oxygen_saturation": rnd.randint(90, 100),
        })
    return out


def pct(sorted_ms, p):
    return sorted_ms[min(len(sorted_ms) - 1, int(round(p / 100 * (len(sorted_ms) - 1))))]


def run(base, token, bodies, concurrency):
    t0 = time.perf_counter()
    with ThreadPoolExecutor(max_workers=concurrency) as pool:
        results = list(pool.map(lambda b: call(f"{base}/predict/risk", b, token), bodies))
    wall = time.perf_counter() - t0
    ok = sorted(ms for st, _, ms in results if st == 200)
    errors = len(results) - len(ok)
    cached = sum(1 for st, p, _ in results if st == 200 and p.get("cached"))
    if not ok:
        return {"requests": len(results), "errors": errors, "note": "no successful responses"}
    return {
        "requests": len(results), "errors": errors, "cached_responses": cached,
        "req_per_s": round(len(results) / wall, 1),
        "p50_ms": round(statistics.median(ok), 1), "p95_ms": round(pct(ok, 95), 1), "p99_ms": round(pct(ok, 99), 1),
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--fastapi", default="http://localhost:8080")
    ap.add_argument("--spring", default="http://localhost:8081")
    ap.add_argument("--patient-id", type=int, default=1)
    ap.add_argument("--requests", type=int, default=300)
    ap.add_argument("--concurrency", type=int, default=20)
    ap.add_argument("--email", default="spring@test.com")
    ap.add_argument("--password", default="Test@1234")
    ap.add_argument("--seed", type=int, default=42)
    ap.add_argument("--out", default="benchmark_results.json")
    a = ap.parse_args()

    targets = {"FastAPI": a.fastapi, "Spring": a.spring}
    tokens = {name: login(base, a.email, a.password) for name, base in targets.items()}

    results = {}
    for name, base in targets.items():
        # warm-up: JIT, connection pools, model load (results discarded)
        run(base, tokens[name], make_requests(a.patient_id, 20, a.seed + 999), a.concurrency)
        # miss scenario: seed differs per service so neither benefits from the other's cache keys
        miss_bodies = make_requests(a.patient_id, a.requests, a.seed)
        results[(name, "miss")] = run(base, tokens[name], miss_bodies, a.concurrency)
        # hit scenario: prime the cache with one request, then repeat the identical request
        same = make_requests(a.patient_id, 1, a.seed + 7)[0]
        call(f"{base}/predict/risk", same, tokens[name])
        results[(name, "hit")] = run(base, tokens[name], [same] * a.requests, a.concurrency)

    print(f"\n{a.requests} requests per scenario, concurrency {a.concurrency}, patient {a.patient_id}\n")
    print("| Scenario | Service | req/s | p50 ms | p95 ms | p99 ms | errors | cached |")
    print("|---|---|---|---|---|---|---|---|")
    for scenario in ("miss", "hit"):
        for name in targets:
            r = results[(name, scenario)]
            print(f"| {scenario} | {name} | {r.get('req_per_s','-')} | {r.get('p50_ms','-')} | {r.get('p95_ms','-')} | "
                  f"{r.get('p99_ms','-')} | {r['errors']} | {r.get('cached_responses','-')} |")
    json.dump({f"{n}/{s}": v for (n, s), v in results.items()}, open(a.out, "w"), indent=2)
    print(f"\nSaved {a.out}\n")
    print("Clean up the prediction rows this run created:")
    print("  DELETE FROM predictions WHERE id > <MAX(id) you noted before the run>;")


if __name__ == "__main__":
    main()
