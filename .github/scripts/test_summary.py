#!/usr/bin/env python3
"""Summarizes the results of one test job for the QA report.

Reads JUnit XML files (Maven Surefire, Vitest, Gradle, Newman, Playwright), an optional coverage report (JaCoCo
XML or the Vitest json-summary) or a k6 summary export, writes the totals to a JSON file that the report job
collects, and appends a Markdown table to the GitHub job summary.

Usage:
  test_summary.py --name auth --kind unit --junit 'target/surefire-reports/*.xml' \
      --jacoco target/site/jacoco/jacoco.xml --out reports/summary.json
  test_summary.py --name load --kind load --k6 summary.json --out summary.json
"""
import argparse
import glob
import json
import os
import sys
import xml.etree.ElementTree as ElementTree


def leaf_suites(root):
    """Test suites that hold test cases (nested suites are not counted twice)."""
    suites = [root] if root.tag == "testsuite" else []
    suites += list(root.iter("testsuite"))
    unique = []
    for suite in suites:
        if suite not in unique and suite.find("testsuite") is None:
            unique.append(suite)
    return unique


def read_junit(patterns):
    totals = {"total": 0, "failed": 0, "skipped": 0, "durationSeconds": 0.0, "failures": []}
    files = sorted({path for pattern in patterns for path in glob.glob(pattern, recursive=True)})
    for path in files:
        try:
            root = ElementTree.parse(path).getroot()
        except ElementTree.ParseError as error:
            print(f"Skipping {path}: {error}", file=sys.stderr)
            continue
        for suite in leaf_suites(root):
            for case in suite.iter("testcase"):
                totals["total"] += 1
                totals["durationSeconds"] += float(case.get("time") or 0)
                if case.find("skipped") is not None:
                    totals["skipped"] += 1
                elif case.find("failure") is not None or case.find("error") is not None:
                    totals["failed"] += 1
                    name = " > ".join(filter(None, [case.get("classname"), case.get("name")]))
                    if len(totals["failures"]) < 25:
                        totals["failures"].append(name)
    totals["passed"] = totals["total"] - totals["failed"] - totals["skipped"]
    totals["durationSeconds"] = round(totals["durationSeconds"], 1)
    totals["files"] = len(files)
    return totals


def percent(missed, covered):
    total = missed + covered
    return round(100.0 * covered / total, 1) if total else None


def read_jacoco(path):
    root = ElementTree.parse(path).getroot()
    counters = {counter.get("type"): counter for counter in root.findall("counter")}
    result = {}
    for kind, key in (("LINE", "lines"), ("BRANCH", "branches"), ("INSTRUCTION", "instructions")):
        counter = counters.get(kind)
        if counter is not None:
            result[key] = percent(int(counter.get("missed")), int(counter.get("covered")))
    return result


def read_vitest_coverage(path):
    with open(path, encoding="utf-8") as file:
        total = json.load(file)["total"]
    return {"lines": total["lines"]["pct"], "branches": total["branches"]["pct"],
            "statements": total["statements"]["pct"]}


def read_k6(path):
    with open(path, encoding="utf-8") as file:
        metrics = json.load(file)["metrics"]
    duration = metrics.get("http_req_duration", {})
    requests = metrics.get("http_reqs", {})
    failed = metrics.get("http_req_failed", {})
    checks = metrics.get("checks", {})
    return {
        "requests": requests.get("count", 0),
        "requestsPerSecond": round(requests.get("rate", 0), 2),
        "errorRate": round(100.0 * failed.get("value", 0), 2),
        "checksPassed": checks.get("passes", 0),
        "checksFailed": checks.get("fails", 0),
        "latencyMs": {key: round(duration[key], 1) for key in ("avg", "med", "p(90)", "p(95)", "p(99)", "max")
                      if key in duration},
    }


def markdown(summary):
    lines = [f"### {summary['kind'].capitalize()} tests: {summary['name']}", ""]
    if summary["kind"] == "load":
        load = summary["load"]
        latency = load["latencyMs"]
        lines += ["| Requests | Req/s | Errors | p50 | p95 | p99 | Max |", "|---|---|---|---|---|---|---|",
                  f"| {load['requests']} | {load['requestsPerSecond']} | {load['errorRate']} % "
                  f"| {latency.get('med', '-')} ms | {latency.get('p(95)', '-')} ms | {latency.get('p(99)', '-')} ms "
                  f"| {latency.get('max', '-')} ms |"]
    else:
        lines += ["| Total | Passed | Failed | Skipped | Duration |", "|---|---|---|---|---|",
                  f"| {summary['total']} | {summary['passed']} | {summary['failed']} | {summary['skipped']} "
                  f"| {summary['durationSeconds']} s |"]
    coverage = summary.get("coverage")
    if coverage:
        parts = [f"{key} {value} %" for key, value in coverage.items() if value is not None]
        lines += ["", "Coverage: " + ", ".join(parts)]
    if summary.get("failures"):
        lines += ["", "Failed tests:"] + [f"- `{name}`" for name in summary["failures"]]
    return "\n".join(lines) + "\n\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--name", required=True)
    parser.add_argument("--kind", required=True, choices=["unit", "functional", "e2e", "load"])
    parser.add_argument("--junit", action="append", default=[], help="glob of JUnit XML files (repeatable)")
    parser.add_argument("--jacoco", help="JaCoCo XML report")
    parser.add_argument("--vitest-coverage", help="Vitest coverage-summary.json")
    parser.add_argument("--k6", help="k6 --summary-export file")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    summary = {"name": args.name, "kind": args.kind}
    if args.k6:
        load = read_k6(args.k6) if os.path.exists(args.k6) else None
        summary.update({"total": 0, "passed": 0, "failed": 0, "skipped": 0, "durationSeconds": 0,
                        "failures": [], "load": load})
        if load is None:
            summary["failures"] = ["k6 did not produce a summary"]
    else:
        summary.update(read_junit(args.junit))
    if args.jacoco and os.path.exists(args.jacoco):
        summary["coverage"] = read_jacoco(args.jacoco)
    if args.vitest_coverage and os.path.exists(args.vitest_coverage):
        summary["coverage"] = read_vitest_coverage(args.vitest_coverage)

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as file:
        json.dump(summary, file, indent=2)

    step_summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if step_summary and (summary.get("load") or args.kind != "load"):
        with open(step_summary, "a", encoding="utf-8") as file:
            file.write(markdown(summary))
    print(markdown(summary))


if __name__ == "__main__":
    main()
