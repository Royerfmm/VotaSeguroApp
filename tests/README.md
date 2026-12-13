# Tests against QA

Automated tests that run against a deployed environment (QA). Unit and component tests live next to the code of
each part and run in the CI workflow.

| Folder | Kind | Tool | When it runs |
|---|---|---|---|
| `functional/` | API functional tests | Postman collection run with Newman | Deploy QA, after the deployment |
| `e2e/` | End-to-end tests of the web console | Playwright (Chromium) | Deploy QA, after the functional tests |
| `load/` | Load test of the API | k6 | Deploy QA, after the E2E tests: 100,000 requests in one minute (about 1,667 per second) after a 30 second warm-up |

All of them sign in with the `qa-automation` account, which only exists in QA. Its password is in AWS Secrets
Manager (`votaseguro-qa/auth/qa-automation-password`) and the workflows read it from there. Each run registers a
test voter with a random valid national id, named `QA AUTO`, and leaves it inactive at the end.

Every request carries a transaction id that starts with `qa-` (`qa-func-`, `qa-load-`), so it can be found in the
logs of the microservices and in Grafana.

## Results

Each Deploy QA run uploads the artifact `qa-test-report-<date>-<run>` with `index.html` (summary of every kind of
test with links), the unit test and coverage reports, the Newman and Playwright reports and the logs of the
microservices taken from CloudWatch Logs. A manual Deploy QA run also runs the unit tests first, so its report
holds every kind of test. Artifacts are kept for 30 days.

## Running them from a computer

```bash
export API_URL=<QA API URL> WEB_URL=<QA web URL> QA_TEST_PASSWORD=<password>

cd tests/functional && npm ci && bash run.sh
cd tests/e2e && npm ci && npx playwright install chromium && npx playwright test
docker run --rm -v "$PWD/tests/load:/scripts" -e API_URL -e QA_TEST_PASSWORD grafana/k6:1.8.3 run /scripts/qa-load.js
```

The collection can also be opened in Postman: import `functional/votaseguro.postman_collection.json` and
`functional/qa.postman_environment.json`, then fill in `baseUrl` and `password`.

The account has one session per client type: the functional tests use `MOBILE`, the E2E tests `WEB` and the load
test `DESKTOP`, so they do not block each other.
