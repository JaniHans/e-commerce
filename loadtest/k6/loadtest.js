/**
 * SC-21.0 load test — k6 orchestrator.
 *
 * Three scenarios mimic real user behaviour:
 *   1. Browse  (HTTP) — home, PLP facets + filter, PDP (inStock), related
 *   2. Search  (HTTP) — typeahead suggestions, filtered + sorted results
 *   3. Purchase (HTTP) — register, cart, checkout, Stripe pm_card_visa, confirm
 *
 * Combined peak is ~50 concurrent VUs (30 browse + 15 search + 5 purchase).
 *
 * Run with:
 *   docker compose -f docker-compose.yml -f docker-compose.loadtest.yml \
 *       --profile loadtest run --rm k6 run /scripts/loadtest.js
 *
 * Smoke (1 VU, 1 iteration per scenario):
 *   ... run --rm k6 run /scripts/loadtest.js -e SMOKE=true
 *
 * Isolation (one scenario; optional constant-VU probe):
 *   ... run --rm k6 run /scripts/loadtest.js -e SCENARIO=browse
 *   ... run --rm k6 run /scripts/loadtest.js -e SCENARIO=search -e VUS=50 -e DURATION=2m
 *   ... run --rm k6 run /scripts/loadtest.js -e SCENARIO=purchase -e VUS=5 -e DURATION=2m
 */
import { Counter, Rate, Trend } from "k6/metrics";
import browseScenario from "./browse.js";
import searchScenario from "./search.js";
import purchaseScenario from "./purchase.js";

export const transactionsCompleted = new Counter("transactions_completed");
export const transactionErrors = new Counter("transaction_errors");
export const transactionSuccess = new Rate("transaction_success");
export const browseLatency = new Trend("browse_iteration_duration", true);
export const searchLatency = new Trend("search_iteration_duration", true);
export const purchaseLatency = new Trend("purchase_iteration_duration", true);

const IS_SMOKE = (__ENV.SMOKE || "").toLowerCase() === "true";
const SCENARIO = (__ENV.SCENARIO || "").toLowerCase();
const ISOLATION_VUS = __ENV.VUS ? Number.parseInt(__ENV.VUS, 10) : 0;
const ISOLATION_DURATION = __ENV.DURATION || "2m";

const smokeThresholds = {
    checks: ["rate>0.8"],
    transaction_success: ["rate==1"],
};

const fullThresholds = {
    http_req_duration: ["p(90)<2000", "p(95)<5000"],
    http_req_failed: ["rate<0.05"],
    checks: ["rate>0.95"],
    transaction_success: ["rate>0.98"],
    transactions_completed: ["count>0"],
};

const isolationThresholds = {
    http_req_duration: ["p(90)<2000", "p(95)<5000"],
    http_req_failed: ["rate<0.05"],
    checks: ["rate>0.95"],
};

/**
 * Isolated constant-VU probe, or the scenario's own ramp when VUS is unset.
 *
 * @param {string} execName
 * @param {Array<{duration: string, target: number}>} stages
 * @param {number} startVUs
 * @returns {object}
 */
function isolationOrRamp(execName, stages, startVUs) {
    if (ISOLATION_VUS > 0) {
        return {
            executor: "constant-vus",
            exec: execName,
            vus: ISOLATION_VUS,
            duration: ISOLATION_DURATION,
            gracefulStop: "30s",
        };
    }
    return {
        executor: "ramping-vus",
        exec: execName,
        startVUs,
        stages,
        gracefulRampDown: "30s",
    };
}

const browseStages = [
    { duration: "1m", target: 10 },
    { duration: "2m", target: 30 },
    { duration: "2m", target: 30 },
    { duration: "1m", target: 0 },
];

const searchStages = [
    { duration: "1m", target: 5 },
    { duration: "2m", target: 15 },
    { duration: "2m", target: 15 },
    { duration: "1m", target: 0 },
];

const purchaseStages = [
    { duration: "1m", target: 2 },
    { duration: "2m", target: 5 },
    { duration: "2m", target: 5 },
    { duration: "1m", target: 0 },
];

function smokeScenarios() {
    const all = {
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
            maxDuration: "60s",
        },
        purchase_smoke: {
            executor: "shared-iterations",
            vus: 1,
            iterations: 1,
            exec: "purchaseExec",
            maxDuration: "120s",
        },
    };
    if (SCENARIO === "browse") {
        return { browse_smoke: all.browse_smoke };
    }
    if (SCENARIO === "search") {
        return { search_smoke: all.search_smoke };
    }
    if (SCENARIO === "purchase") {
        return { purchase_smoke: all.purchase_smoke };
    }
    return all;
}

function fullScenarios() {
    const all = {
        browse: isolationOrRamp("browseExec", browseStages, 1),
        search: isolationOrRamp("searchExec", searchStages, 1),
        purchase: isolationOrRamp("purchaseExec", purchaseStages, 1),
    };
    if (SCENARIO === "browse") {
        return { browse: all.browse };
    }
    if (SCENARIO === "search") {
        return { search: all.search };
    }
    if (SCENARIO === "purchase") {
        return { purchase: all.purchase };
    }
    return all;
}

function thresholdsForRun() {
    if (IS_SMOKE) {
        return smokeThresholds;
    }
    if (SCENARIO === "browse" || SCENARIO === "search") {
        return isolationThresholds;
    }
    return fullThresholds;
}

export const options = {
    scenarios: IS_SMOKE ? smokeScenarios() : fullScenarios(),
    thresholds: thresholdsForRun(),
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

export function purchaseExec() {
    const start = Date.now();
    try {
        const completed = purchaseScenario();
        if (completed === "inventory") {
            // Stock miss is a measured bottleneck, not a failed paid transaction.
            return;
        }
        transactionSuccess.add(completed);
        if (completed) {
            transactionsCompleted.add(1);
        } else {
            transactionErrors.add(1);
        }
    } catch (e) {
        transactionSuccess.add(false);
        transactionErrors.add(1);
    } finally {
        purchaseLatency.add(Date.now() - start);
    }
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
    const p90 = values("http_req_duration")["p(90)"];
    const p95 = values("http_req_duration")["p(95)"];
    const peakVus = values("vus_max").max;
    const broke = p95 != null && p95 > 5000;
    const breakingPoint = broke
        ? `exceeded 5s during this run; peak was ${peakVus} VUs`
        : `did not exceed 5s at ${peakVus} VUs`;

    const report = [
        "",
        "SC-21.0",
        `Scenario filter: ${SCENARIO || "combined"}`,
        `Peak concurrent VUs (vus_max): ${peakVus ?? "n/a"}`,
        `HTTP p90: ${ms("http_req_duration", "p(90)")} (target 2000 ms)`,
        `HTTP p95: ${ms("http_req_duration", "p(95)")} (limit 5000 ms)`,
        `5s p95 limit exceeded: ${broke ? "yes" : "no"}`,
        `Max concurrent users before p95 > 5s: ${breakingPoint}`,
        `HTTP throughput: ${durationSec > 0 ? (httpReqs / durationSec).toFixed(2) : "n/a"} req/s (${httpReqs} req in ${durationSec.toFixed(0)} s)`,
        `Transaction throughput: ${durationSec > 0 ? (orders / durationSec).toFixed(2) : "n/a"} orders/s (${orders} paid in ${durationSec.toFixed(0)} s)`,
        `Transaction success: ${pct("transaction_success")}`,
        `HTTP errors: ${pct("http_req_failed")}`,
        `Inventory exhausted: ${countOf("inventory_exhausted")}`,
        `Browse iteration p95: ${ms("browse_iteration_duration", "p(95)")}`,
        `Search iteration p95: ${ms("search_iteration_duration", "p(95)")}`,
        `Purchase iteration p95: ${ms("purchase_iteration_duration", "p(95)")}`,
        "",
    ].join("\n");

    return { stdout: report };
}
