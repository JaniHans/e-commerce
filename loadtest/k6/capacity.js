/**
 * HTTP capacity probe used to bracket the concurrency where API p95 exceeds five seconds.
 *
 * Run the same two-minute probe at increasing VU levels:
 *   k6 run /scripts/capacity.js --env VUS=200
 */
import browseScenario from "./browse.js";
import searchScenario from "./search.js";

const vus = Number.parseInt(__ENV.VUS || "200", 10);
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
