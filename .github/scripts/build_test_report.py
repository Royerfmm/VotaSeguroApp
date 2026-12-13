#!/usr/bin/env python3
"""Builds the consolidated test report of one pipeline run.

Reads every summary.json found under the input folder (one per test job, written by test_summary.py), together
with the reports and logs next to them, and writes index.html and report.md to the input folder, so the folder
can be uploaded as one artifact. The Markdown is also appended to the GitHub job summary.

Environment: ENVIRONMENT, COMMIT_SHA, IMAGE_TAG, API_URL, WEB_URL, RUN_URL, JOB_RESULTS (JSON of the needs
context: the result of every job of the run).
"""
import datetime
import html
import json
import os
import sys

KIND_TITLES = {
    "unit": "Unit tests and coverage",
    "functional": "API functional tests",
    "e2e": "End-to-end tests (web)",
    "load": "Load test",
}
KIND_ORDER = ["unit", "functional", "e2e", "load"]
# Main report of each kind of test, relative to the folder of its summary.json.
ENTRY_POINTS = ["coverage/index.html", "newman-report.html", "playwright-report/index.html", "k6-report.html"]


def find_summaries(root):
    summaries = []
    for folder, _, files in os.walk(root):
        if "summary.json" in files:
            with open(os.path.join(folder, "summary.json"), encoding="utf-8") as file:
                summary = json.load(file)
            summary["folder"] = os.path.relpath(folder, root)
            summary["links"] = [os.path.join(summary["folder"], entry) for entry in ENTRY_POINTS
                                if os.path.exists(os.path.join(folder, entry))]
            summaries.append(summary)
    return sorted(summaries, key=lambda s: (KIND_ORDER.index(s["kind"]) if s["kind"] in KIND_ORDER else 9, s["name"]))


def status_of(summary):
    if summary["kind"] == "load":
        load = summary.get("load")
        return "FAILED" if not load or load["errorRate"] >= 1 else "PASSED"
    if summary["total"] == 0:
        return "NO TESTS"
    return "FAILED" if summary["failed"] else "PASSED"


def coverage_text(summary):
    coverage = summary.get("coverage") or {}
    lines = coverage.get("lines")
    return "-" if lines is None else f"{lines} %"


def log_files(root):
    logs = []
    for folder, _, files in os.walk(root):
        for name in sorted(files):
            if name.endswith(".log") or name == "containers.txt":
                logs.append(os.path.relpath(os.path.join(folder, name), root))
    return sorted(logs)


def build(root):
    summaries = find_summaries(root)
    job_results = json.loads(os.environ.get("JOB_RESULTS") or "{}")
    failed_jobs = sorted(name for name, job in job_results.items() if job.get("result") not in ("success", "skipped"))
    overall = "FAILED" if failed_jobs or any(status_of(s) == "FAILED" for s in summaries) else "PASSED"
    now = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    meta = {
        "Environment": os.environ.get("ENVIRONMENT", "qa").upper(),
        "Date": now,
        "Commit": os.environ.get("COMMIT_SHA", "-"),
        "Image tag": os.environ.get("IMAGE_TAG", "-"),
        "API": os.environ.get("API_URL", "-"),
        "Web": os.environ.get("WEB_URL", "-"),
        "Pipeline run": os.environ.get("RUN_URL", "-"),
    }
    logs = log_files(root)

    # Markdown (job summary and report.md)
    md = [f"## QA test report: {overall}", ""]
    md += [f"- **{key}:** {value}" for key, value in meta.items()]
    if failed_jobs:
        md += ["", "Jobs that did not succeed: " + ", ".join(f"`{name}`" for name in failed_jobs)]
    md += ["", "| Kind | Component | Result | Tests | Passed | Failed | Skipped | Coverage (lines) |",
           "|---|---|---|---|---|---|---|---|"]
    for s in summaries:
        if s["kind"] == "load":
            load = s.get("load") or {}
            latency = load.get("latencyMs", {})
            md.append(f"| {s['kind']} | {s['name']} | {status_of(s)} | {load.get('requests', 0)} requests | "
                      f"{load.get('requestsPerSecond', 0)} req/s | {load.get('errorRate', '-')} % errors | "
                      f"p95 {latency.get('p(95)', '-')} ms | - |")
        else:
            md.append(f"| {s['kind']} | {s['name']} | {status_of(s)} | {s['total']} | {s['passed']} | {s['failed']} "
                      f"| {s['skipped']} | {coverage_text(s)} |")
    md += ["", f"Logs collected: {len(logs)} file(s). Download the artifact and open index.html for every report.", ""]
    markdown = "\n".join(md)

    # HTML
    def esc(value):
        return html.escape(str(value))

    sections = []
    for kind in KIND_ORDER:
        rows = [s for s in summaries if s["kind"] == kind]
        if not rows:
            continue
        body = []
        for s in rows:
            links = " ".join(f'<a href="{esc(link)}">{esc(os.path.basename(os.path.dirname(link)) if link.endswith("index.html") else os.path.basename(link))}</a>'
                             for link in s["links"])
            failures = "".join(f"<li><code>{esc(name)}</code></li>" for name in s.get("failures", []))
            if kind == "load":
                load = s.get("load") or {}
                latency = load.get("latencyMs", {})
                cells = (f"<td>{load.get('requests', 0)}</td><td>{load.get('requestsPerSecond', 0)}</td>"
                         f"<td>{load.get('errorRate', '-')} %</td><td>{latency.get('med', '-')} ms</td>"
                         f"<td>{latency.get('p(95)', '-')} ms</td><td>{latency.get('p(99)', '-')} ms</td>")
            else:
                cells = (f"<td>{s['total']}</td><td>{s['passed']}</td><td>{s['failed']}</td><td>{s['skipped']}</td>"
                         f"<td>{s['durationSeconds']} s</td><td>{coverage_text(s)}</td>")
            body.append(f'<tr><td>{esc(s["name"])}</td><td class="{status_of(s).replace(" ", "-").lower()}">'
                        f'{status_of(s)}</td>{cells}<td>{links}</td></tr>'
                        + (f'<tr><td></td><td colspan="8"><ul>{failures}</ul></td></tr>' if failures else ""))
        if kind == "load":
            head = "<th>Requests</th><th>Req/s</th><th>Errors</th><th>p50</th><th>p95</th><th>p99</th>"
        else:
            head = "<th>Tests</th><th>Passed</th><th>Failed</th><th>Skipped</th><th>Duration</th><th>Coverage</th>"
        sections.append(f"<h2>{esc(KIND_TITLES[kind])}</h2><table><tr><th>Component</th><th>Result</th>{head}"
                        f"<th>Report</th></tr>{''.join(body)}</table>")
    log_items = "".join(f'<li><a href="{esc(path)}">{esc(path)}</a></li>' for path in logs) or "<li>No logs</li>"
    meta_rows = "".join(f"<tr><th>{esc(k)}</th><td>{esc(v)}</td></tr>" for k, v in meta.items())
    failed_note = (f"<p class=\"failed\">Jobs that did not succeed: {esc(', '.join(failed_jobs))}</p>"
                   if failed_jobs else "")
    page = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>VotaSeguro QA test report</title>
<style>
  body {{ font-family: system-ui, sans-serif; margin: 24px; color: #1f2933; background: #ffffff; }}
  h1 span {{ padding: 2px 10px; border-radius: 4px; color: #fff; }}
  table {{ border-collapse: collapse; margin: 8px 0 24px; min-width: 60%; }}
  th, td {{ border: 1px solid #d0d7de; padding: 6px 10px; text-align: left; vertical-align: top; }}
  th {{ background: #f3f5f7; }}
  .passed {{ color: #116329; font-weight: 600; }}
  .failed {{ color: #b42318; font-weight: 600; }}
  .no-tests {{ color: #8a6d00; font-weight: 600; }}
  h1 span.passed {{ background: #116329; color: #fff; }}
  h1 span.failed {{ background: #b42318; color: #fff; }}
</style>
</head>
<body>
<h1>VotaSeguro QA test report <span class="{overall.lower()}">{overall}</span></h1>
<table>{meta_rows}</table>
{failed_note}
{''.join(sections)}
<h2>Logs of the microservices</h2>
<p>CloudWatch logs of the ECS services, the Lambda authorizer and API Gateway during the run. <code>test-requests.log</code> keeps only the requests
made by the tests (transaction ids starting with <code>qa-</code>); search the same id in Grafana.</p>
<ul>{log_items}</ul>
</body>
</html>
"""
    with open(os.path.join(root, "index.html"), "w", encoding="utf-8") as file:
        file.write(page)
    with open(os.path.join(root, "report.md"), "w", encoding="utf-8") as file:
        file.write(markdown)
    step_summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if step_summary:
        with open(step_summary, "a", encoding="utf-8") as file:
            file.write(markdown)
    print(markdown)
    return overall


if __name__ == "__main__":
    build(sys.argv[1] if len(sys.argv) > 1 else "report")
