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
import { Counter, Trend } from "k6/metrics";
import browseScenario from "./browse.js";
import searchScenario from "./search.js";
import purchaseScenario from "./purchase.js";

// Custom metrics
export const transactionsCompleted = new Counter("transactions_completed");
export const transactionErrors = new Counter("transaction_errors");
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
        await purchaseScenario();
        transactionsCompleted.add(1);
    } catch (e) {
        transactionErrors.add(1);
    }
    purchaseLatency.add(Date.now() - start);
}
