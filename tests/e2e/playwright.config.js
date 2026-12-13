// End-to-end tests of the web console against a deployed environment (QA in the pipeline).
// Required: WEB_URL and QA_TEST_PASSWORD. Optional: QA_TEST_USERNAME, QA_TEST_EMAIL, REPORT_DIR.
import { defineConfig, devices } from '@playwright/test';

const reportDir = process.env.REPORT_DIR ?? 'reports';

export default defineConfig({
  testDir: './tests',
  // The tests share one account with a single web session, so they run one after the other.
  fullyParallel: false,
  workers: 1,
  // No retries: a second attempt would register the voter twice and hide the real failure.
  retries: 0,
  timeout: 60_000,
  expect: { timeout: 15_000 },
  reporter: [
    ['list'],
    ['html', { outputFolder: `${reportDir}/playwright-report`, open: 'never' }],
    ['junit', { outputFile: `${reportDir}/e2e-junit.xml` }],
  ],
  outputDir: `${reportDir}/test-results`,
  use: {
    baseURL: process.env.WEB_URL,
    locale: 'es-EC',
    timezoneId: 'America/Guayaquil',
    // Evidence: screenshot at the end of every test and a video when a test fails.
    screenshot: 'on',
    video: 'retain-on-failure',
    // No trace: it records the network, including the sign-in request, and the reports are public.
    trace: 'off',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
});
