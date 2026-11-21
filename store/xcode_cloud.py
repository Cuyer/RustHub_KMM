#!/usr/bin/env python3
"""Start and watch Xcode Cloud builds from a terminal, through the App Store
Connect API.

The iOS side of `fastlane ios beta`. RustHub's App Store archives are built by
the Xcode Cloud workflow "App Store" (manual start, post-action: TestFlight
external testing -> Beta App Review), where the release signing plus the
RUSTHUB_RC_APPLE_KEY environment live already. A beta macOS build host is no
longer a reason: this Mac runs release macOS 27.0 since 2026-09-15, so its
archives are not refused as ITMS-90111. So
"publish an iOS build" means "start that workflow on the pushed branch and
wait", which is what this does.

    python3 store/xcode_cloud.py status --app 6806835447 [--workflow "App Store"]
    python3 store/xcode_cloud.py start  --app 6806835447 --branch main [--wait]
    python3 store/xcode_cloud.py wait   --run <ciBuildRun id> [--timeout 3600]

Credentials, from the environment (fastlane's .env loads them):
    ASC_KEY_ID, ASC_ISSUER_ID and either ASC_KEY_PATH (the .p8) or
    ASC_KEY_CONTENT (the .p8, base64). The key needs the App Manager role;
    Xcode Cloud endpoints refuse Developer keys.

Needs PyJWT + cryptography (`python3 -m pip install pyjwt cryptography`); the
rest is stdlib.
"""
from __future__ import annotations

import argparse
import base64
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

BASE = "https://api.appstoreconnect.apple.com"
TERMINAL = {"SUCCEEDED", "FAILED", "ERRORED", "CANCELED", "SKIPPED"}


def _token() -> str:
    try:
        import jwt  # PyJWT
    except ImportError:  # pragma: no cover - environment
        sys.exit("PyJWT missing: python3 -m pip install pyjwt cryptography")
    key_id = os.environ.get("ASC_KEY_ID")
    issuer = os.environ.get("ASC_ISSUER_ID")
    key_path = os.environ.get("ASC_KEY_PATH")
    key_content = os.environ.get("ASC_KEY_CONTENT")
    missing = [n for n, v in (("ASC_KEY_ID", key_id), ("ASC_ISSUER_ID", issuer)) if not v]
    if missing:
        sys.exit(f"missing {', '.join(missing)} — see fastlane/.env.example")
    if not (key_path or key_content):
        # Where App Store Connect's download lands and where the Fastfile's own
        # asc_api_key looks: the same default, so one .env serves both.
        key_path = f"~/.appstoreconnect/private_keys/AuthKey_{key_id}.p8"
    if key_path:
        key_path = os.path.expanduser(key_path)
        if not os.path.exists(key_path):
            sys.exit(f"no App Store Connect key at {key_path} (ASC_KEY_PATH)")
        with open(key_path) as handle:
            private_key = handle.read()
    else:
        private_key = base64.b64decode(key_content).decode()
    now = int(time.time())
    return jwt.encode(
        {"iss": issuer, "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
        private_key,
        algorithm="ES256",
        headers={"kid": key_id, "typ": "JWT"},
    )


class Api:
    def __init__(self) -> None:
        self._token = _token()
        self._minted = time.time()

    def _headers(self) -> dict[str, str]:
        if time.time() - self._minted > 900:
            self._token = _token()
            self._minted = time.time()
        return {"Authorization": f"Bearer {self._token}", "Content-Type": "application/json"}

    def call(self, method: str, path: str, params: dict | None = None, body: dict | None = None) -> dict:
        url = BASE + path + (("?" + urllib.parse.urlencode(params, doseq=True)) if params else "")
        data = json.dumps(body).encode() if body is not None else None
        request = urllib.request.Request(url, data=data, headers=self._headers(), method=method)
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                raw = response.read()
                return json.loads(raw) if raw else {}
        except urllib.error.HTTPError as error:
            detail = error.read().decode(errors="replace")
            sys.exit(f"{method} {path} -> HTTP {error.code}: {detail[:600]}")

    def get(self, path: str, params: dict | None = None) -> dict:
        return self.call("GET", path, params)


def attrs(obj: dict | None) -> dict:
    return (obj or {}).get("attributes", {})


def find_workflow(api: Api, app_id: str, workflow_name: str) -> dict:
    products = api.get("/v1/ciProducts", {"filter[productType]": "APP", "include": "app", "limit": 50})
    for product in products.get("data", []):
        app = product.get("relationships", {}).get("app", {}).get("data") or {}
        if app.get("id") != app_id:
            continue
        workflows = api.get(f"/v1/ciProducts/{product['id']}/workflows", {"limit": 50}).get("data", [])
        for workflow in workflows:
            if attrs(workflow).get("name") == workflow_name:
                return workflow
        names = [attrs(w).get("name") for w in workflows]
        sys.exit(f"no workflow named {workflow_name!r} on app {app_id}; it has {names}")
    sys.exit(f"no Xcode Cloud product for app {app_id} (is the key App Manager on this team?)")


def git_reference(api: Api, workflow_id: str, branch: str) -> dict:
    repository = api.get(f"/v1/ciWorkflows/{workflow_id}/repository").get("data") or {}
    if not repository:
        sys.exit("workflow has no repository relationship")
    refs = api.get(f"/v1/scmRepositories/{repository['id']}/gitReferences", {"limit": 200}).get("data", [])
    for ref in refs:
        ref_attrs = attrs(ref)
        if ref_attrs.get("kind") == "BRANCH" and ref_attrs.get("name") == branch:
            return ref
    sys.exit(f"branch {branch!r} not known to Xcode Cloud yet; known: "
             f"{[attrs(r).get('name') for r in refs if attrs(r).get('kind') == 'BRANCH']}")


def describe_run(api: Api, run: dict) -> str:
    run_attrs = attrs(run)
    commit = run_attrs.get("sourceCommit") or {}
    return (f"run #{run_attrs.get('number')} {run_attrs.get('executionProgress')}"
            f"/{run_attrs.get('completionStatus')} start={run_attrs.get('startReason')} "
            f"commit={(commit.get('commitSha') or '')[:10]} created={run_attrs.get('createdDate')}")


def print_run_issues(api: Api, run_id: str) -> None:
    for action in api.get(f"/v1/ciBuildRuns/{run_id}/actions").get("data", []):
        action_attrs = attrs(action)
        print(f"  action {action_attrs.get('name')}: {action_attrs.get('executionProgress')}"
              f"/{action_attrs.get('completionStatus')}")
        if action_attrs.get("completionStatus") in {"FAILED", "ERRORED"}:
            issues = api.get(f"/v1/ciBuildActions/{action['id']}/issues", {"limit": 50}).get("data", [])
            for issue in issues:
                issue_attrs = attrs(issue)
                if issue_attrs.get("issueType") == "ERROR":
                    source = (issue_attrs.get("fileSource") or {}).get("path") or ""
                    print(f"    ERROR {issue_attrs.get('message')!r} {source}")


def print_run_builds(api: Api, run_id: str) -> None:
    builds = api.get(f"/v1/ciBuildRuns/{run_id}/builds", {"limit": 10}).get("data", [])
    for build in builds:
        build_attrs = attrs(build)
        print(f"  build {build_attrs.get('version')} processing={build_attrs.get('processingState')}"
              f" uploaded={build_attrs.get('uploadedDate')}")


def wait_for_run(api: Api, run_id: str, timeout: int, poll: int) -> int:
    started = time.time()
    last = None
    while True:
        run = api.get(f"/v1/ciBuildRuns/{run_id}").get("data") or {}
        run_attrs = attrs(run)
        state = (run_attrs.get("executionProgress"), run_attrs.get("completionStatus"))
        if state != last:
            print(describe_run(api, run), flush=True)
            last = state
        if run_attrs.get("completionStatus") in TERMINAL or run_attrs.get("executionProgress") == "COMPLETE":
            status = run_attrs.get("completionStatus")
            print_run_issues(api, run_id)
            print_run_builds(api, run_id)
            return 0 if status == "SUCCEEDED" else 1
        if time.time() - started > timeout:
            print(f"still {state} after {timeout}s; keep watching with: "
                  f"python3 store/xcode_cloud.py wait --run {run_id}", flush=True)
            return 2
        time.sleep(poll)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="command", required=True)
    for name in ("status", "start"):
        p = sub.add_parser(name)
        p.add_argument("--app", required=True, help="App Store Connect app id")
        p.add_argument("--workflow", default="App Store", help="workflow name (default: App Store)")
    sub.choices["status"].add_argument("--limit", type=int, default=5)
    start = sub.choices["start"]
    start.add_argument("--branch", default="main")
    start.add_argument("--wait", action="store_true")
    start.add_argument("--timeout", type=int, default=3600)
    start.add_argument("--poll", type=int, default=60)
    wait = sub.add_parser("wait")
    wait.add_argument("--run", required=True)
    wait.add_argument("--timeout", type=int, default=3600)
    wait.add_argument("--poll", type=int, default=60)
    actions = sub.add_parser("actions")
    actions.add_argument("--run", required=True)
    args = parser.parse_args()

    api = Api()
    if args.command == "actions":
        print_run_issues(api, args.run)
        return 0
    if args.command == "wait":
        return wait_for_run(api, args.run, args.timeout, args.poll)

    workflow = find_workflow(api, args.app, args.workflow)
    if args.command == "status":
        runs = api.get(f"/v1/ciWorkflows/{workflow['id']}/buildRuns",
                       {"limit": args.limit, "sort": "-number"}).get("data", [])
        print(f"workflow {attrs(workflow).get('name')!r} ({workflow['id']}) enabled={attrs(workflow).get('isEnabled')}")
        for run in runs:
            print(describe_run(api, run))
        return 0

    reference = git_reference(api, workflow["id"], args.branch)
    body = {"data": {"type": "ciBuildRuns", "relationships": {
        "workflow": {"data": {"type": "ciWorkflows", "id": workflow["id"]}},
        "sourceBranchOrTag": {"data": {"type": "scmGitReferences", "id": reference["id"]}},
    }}}
    run = api.call("POST", "/v1/ciBuildRuns", body=body).get("data") or {}
    print(f"started {describe_run(api, run)} on {args.branch}", flush=True)
    print(f"run id {run.get('id')}", flush=True)
    if not args.wait:
        return 0
    return wait_for_run(api, run["id"], args.timeout, args.poll)


if __name__ == "__main__":
    sys.exit(main())
