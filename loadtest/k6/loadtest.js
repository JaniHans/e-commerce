/**
 * SC-21.0 load test — k6 orchestrator.
 *
 * Three scenarios mimic real user behaviour:
 *   1. Browse  (HTTP) — home, PLP facets, PDP, related products
 *   2. Search  (HTTP) — typeahead suggestions, filtered + sorted results
 *   3. Purchase (browser) — register, add to cart, Stripe checkout, confirmation
 *
 * Run with:
 *   docker compose -f docker-compose.yml -f docker-compose.loadtest.yml \
 *       --profile loadtest run --rm k6 run /scripts/loadtest.js
 *
 * Smoke (1 VU, 1 iteration per scenario):
 *   ... run --rm k6 run /scripts/loadtest.js --env SMOKE=true
 */
import { Counter, Rate, Trend } from "k6/metrics";
import browseScenario from "./browse.js";
import searchScenario from "./search.js";
import purchaseScenario from "./purchase.js";

// Custom metrics
export const transactionsCompleted = new Counter("transactions_completed");
export const transactionErrors = new Counter("transaction_errors");
export const transactionSuccess = new Rate("transaction_success");
export const browseLatency = new Trend("browse_iteration_duration", true);
export const searchLatency = new Trend("search_iteration_duration", true);
export const purchaseLatency = new Trend("purchase_iteration_duration", true);

const IS_SMOKE = (__ENV.SMOKE || "").toLowerCase() === "true";

export const options = IS_SMOKE
    ? {
          scenarios: {
              browse_smoke: {
                  executor: "shared-iterations",
                  vus: 1,
                  iterations: 1,
                  exec: "browseExec",
                  maxDuration: "60s",
              },
              search_smoke: {
                  executor: "shared-iterations",
                  vus: 1,
                  iterations: 1,
                  exec: "searchExec",
                  startTime: "5s",
                  maxDuration: "60s",
              },
              purchase_smoke: {
                  executor: "shared-iterations",
                  vus: 1,
                  iterations: 1,
                  exec: "purchaseExec",
                  startTime: "10s",
                  maxDuration: "120s",
                  options: {
                      browser: {
                          type: "chromium",
                      },
                  },
              },
          },
          thresholds: {
              "checks": ["rate>0.8"],
              "transaction_success": ["rate==1"],
          },
      }
    : {
          scenarios: {
              // Browse: ramp from 1 to 50 VUs over 5 minutes, sustain, then ramp down
              browse: {
                  executor: "ramping-vus",
                  exec: "browseExec",
                  startVUs: 1,
                  stages: [
                      { duration: "1m", target: 10 },
                      { duration: "2m", target: 30 },
                      { duration: "2m", target: 50 },
                      { duration: "2m", target: 70 },
                      { duration: "1m", target: 100 },
                      { duration: "2m", target: 100 },
                      { duration: "1m", target: 0 },
                  ],
                  gracefulRampDown: "30s",
              },
              // Search: slightly lower concurrency — suggestions are per-keystroke
              search: {
                  executor: "ramping-vus",
                  exec: "searchExec",
                  startVUs: 1,
                  stages: [
                      { duration: "1m", target: 5 },
                      { duration: "2m", target: 15 },
                      { duration: "2m", target: 30 },
                      { duration: "2m", target: 50 },
                      { duration: "2m", target: 50 },
                      { duration: "1m", target: 0 },
                  ],
                  gracefulRampDown: "30s",
              },
              // Purchase: browser-based, low VU (Stripe sandbox limits)
              purchase: {
                  executor: "ramping-vus",
                  exec: "purchaseExec",
                  startVUs: 1,
                  stages: [
                      { duration: "2m", target: 2 },
                      { duration: "3m", target: 5 },
                      { duration: "3m", target: 10 },
                      { duration: "2m", target: 10 },
                      { duration: "1m", target: 0 },
                  ],
                  gracefulRampDown: "60s",
                  options: {
                      browser: {
                          type: "chromium",
                      },
                  },
              },
          },
          thresholds: {
              "http_req_duration": ["p(90)<2000", "p(95)<5000"],
              "http_req_failed": ["rate<0.05"],
              "checks": ["rate>0.95"],
              "transaction_success": ["rate>0.98"],
              "transactions_completed": ["count>0"],
          },
      };

export function browseExec() {
    const start = Date.now();
    browseScenario();
    browseLatency.add(Date.now() - start);
}

export function searchExec() {
    const start = Date.now();
    searchScenario();
    searchLatency.add(Date.now() - start);
}

export async function purchaseExec() {
    const start = Date.now();
    try {
        const completed = await purchaseScenario();
        transactionSuccess.add(completed);
        if (completed) {
            transactionsCompleted.add(1);
        } else {
            transactionErrors.add(1);
        }
    } catch (e) {
        transactionSuccess.add(false);
        transactionErrors.add(1);
    }
    purchaseLatency.add(Date.now() - start);
}

/**
 * Prints SC-21.0 figures in the same terminal after the run.
 *
 * @param {object} data - k6 end-of-test payload
 * @returns {{ stdout: string }}
 */
export function handleSummary(data) {
    const values = (name) => (data.metrics[name] && data.metrics[name].values) || {};
    const ms = (name, key) => {
        const value = values(name)[key];
        return value == null ? "n/a" : `${value.toFixed(0)} ms`;
    };
    const countOf = (name) => values(name).count || 0;
    const pct = (name) => {
        const rate = values(name).rate;
        return rate == null ? "n/a" : `${(rate * 100).toFixed(2)} %`;
    };

    const durationSec = data.state.testRunDurationMs / 1000;
    const orders = countOf("transactions_completed");
    const httpReqs = countOf("http_reqs");
    const p95 = values("http_req_duration")["p(95)"];
    const peakVus = values("vus_max").max;
    const broke = p95 != null && p95 > 5000;
    const breakingPoint = broke
        ? `broke during ramp; peak was ${peakVus}`
        : `did not exceed 5s at ${peakVus} VUs`;

    const report = [
        "",
        "SC-21.0",
        `Peak concurrent VUs: ${peakVus ?? "n/a"}`,
        `HTTP p95: ${ms("http_req_duration", "p(95)")} (limit 5000 ms)`,
        `Max concurrent users before p95 > 5s: ${breakingPoint}`,
        `HTTP throughput: ${durationSec > 0 ? (httpReqs / durationSec).toFixed(2) : "n/a"} req/s`,
        `Transaction throughput: ${durationSec > 0 ? (orders / durationSec).toFixed(2) : "n/a"} orders/s (${orders} paid in ${durationSec.toFixed(0)} s)`,
        `Transaction success: ${pct("transaction_success")}`,
        `HTTP errors: ${pct("http_req_failed")}`,
        `Browse iteration p95: ${ms("browse_iteration_duration", "p(95)")}`,
        `Search iteration p95: ${ms("search_iteration_duration", "p(95)")}`,
        `Purchase iteration p95: ${ms("purchase_iteration_duration", "p(95)")}`,
        "",
    ].join("\n");

    return { stdout: report };
}
