/**
 * HTTP capacity probe used to bracket the concurrency where API p95 exceeds five seconds.
 *
 * Default is browse + search only. Purchase stays on a separate low-VU run
 * (Stripe sandbox limits and CSV stock).
 *
 *   k6 run /scripts/capacity.js -e VUS=25 -e DURATION=2m
 *   k6 run /scripts/capacity.js -e VUS=50
 *   k6 run /scripts/capacity.js -e VUS=75
 *   k6 run /scripts/capacity.js -e VUS=100
 *
 * Purchase isolation (keep VUS low):
 *   k6 run /scripts/loadtest.js -e SCENARIO=purchase -e VUS=5 -e DURATION=2m
 */
import browseScenario from "./browse.js";
import searchScenario from "./search.js";

const vus = Number.parseInt(__ENV.VUS || "50", 10);
const duration = __ENV.DURATION || "2m";

export const options = {
    scenarios: {
        capacity: {
            executor: "constant-vus",
            vus,
            duration,
            gracefulStop: "30s",
        },
    },
    thresholds: {
        http_req_duration: ["p(95)<5000"],
        http_req_failed: ["rate<0.05"],
        checks: ["rate>0.95"],
    },
};

export default function capacity() {
    if (__ITER % 2 === 0) {
        browseScenario();
    } else {
        searchScenario();
    }
}

/**
 * Prints the concurrency and throughput figures used in the load-test report.
 *
 * @param {object} data - k6 end-of-test payload
 * @returns {{ stdout: string }}
 */
export function handleSummary(data) {
    const values = (name) => (data.metrics[name] && data.metrics[name].values) || {};
    const durationSec = data.state.testRunDurationMs / 1000;
    const httpReqs = values("http_reqs").count || 0;
    const p95 = values("http_req_duration")["p(95)"];
    const p90 = values("http_req_duration")["p(90)"];
    const failed = values("http_req_failed").rate;
    const observed = values("vus_max").max;
    const broke = p95 != null && p95 > 5000;
    const report = [
        "",
        "SC-21.0 capacity",
        `Configured VUs: ${__ENV.VUS || "50"}`,
        `Observed VUs (vus_max): ${observed ?? "n/a"}`,
        `HTTP p90: ${p90 == null ? "n/a" : `${p90.toFixed(0)} ms`}`,
        `HTTP p95: ${p95 == null ? "n/a" : `${p95.toFixed(0)} ms`} (limit 5000 ms)`,
        `p95 > 5s: ${broke ? "yes" : "no"}`,
        `HTTP throughput: ${durationSec > 0 ? (httpReqs / durationSec).toFixed(2) : "n/a"} req/s (${httpReqs} req in ${durationSec.toFixed(0)} s)`,
        `HTTP errors: ${failed == null ? "n/a" : `${(failed * 100).toFixed(2)} %`}`,
        `Checks: ${values("checks").rate == null ? "n/a" : `${(values("checks").rate * 100).toFixed(2)} %`}`,
        "",
    ].join("\n");
    return { stdout: report };
}
