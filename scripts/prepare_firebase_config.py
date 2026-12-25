#!/usr/bin/env python3
"""Prepare Firebase resources for Android CI without logging configuration values."""
import argparse
import base64
import binascii
import json
import os
from pathlib import Path

PACKAGE = "com.aistudio.hisabkhata.mrxqkp"
ROOT_CONFIG = Path("app/google-services.json")
DEBUG_CONFIG = Path("app/src/debug/google-services.json")
RELEASE_CONFIG = Path("app/src/release/google-services.json")


def fail(message):
    print(f"::error::{message}")
    raise SystemExit(1)


def configured(value):
    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as handle:
            handle.write(f"configured={str(value).lower()}\n")


def validate_real(data):
    try:
        expected = json.loads(Path(".firebaserc").read_text(encoding="utf-8"))["projects"]["default"]
        project = data["project_info"]
        clients = [client for client in data["client"]
                   if client.get("client_info", {}).get("android_client_info", {}).get("package_name") == PACKAGE]
        if project["project_id"] != expected:
            fail("Firebase project does not match .firebaserc; download the config for the existing app.")
        if not project.get("project_number") or not clients:
            fail("Firebase Android configuration does not contain the expected package.")
        client = clients[0]
        if not client["client_info"].get("mobilesdk_app_id") or not any(
            entry.get("current_key") for entry in client.get("api_key", [])
        ):
            fail("Firebase config is missing the Android app ID or client API key.")
        if not any(entry.get("client_type") == 3 and entry.get("client_id")
                   for entry in client.get("oauth_client", [])):
            fail("Firebase config has no web OAuth client ID. Enable Google sign-in and download it again.")
    except (KeyError, TypeError, ValueError, OSError, AttributeError):
        fail("Invalid Firebase Android configuration; download a fresh google-services.json.")


def fixture():
    # Deliberately non-production values; only for compiling the debug variant and running tests.
    return {
        "project_info": {"project_number": "000000000000", "project_id": "hisabkhata-ci-invalid"},
        "client": [{
            "client_info": {
                "mobilesdk_app_id": "1:000000000000:android:0000000000000000000000",
                "android_client_info": {"package_name": PACKAGE},
            },
            "oauth_client": [{"client_id": "000000000000-ci-placeholder.apps.googleusercontent.com", "client_type": 3}],
            "api_key": [{"current_key": "AIza" + "0" * 35}],
        }],
        "configuration_version": "1",
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--allow-test-fixture", action="store_true")
    args = parser.parse_args()
    raw = os.environ.get("GOOGLE_SERVICES_JSON", "").strip()
    encoded = os.environ.get("GOOGLE_SERVICES_JSON_BASE64", "").strip()

    # Never let variant-specific resources override the verified root config in CI.
    if DEBUG_CONFIG.exists() or RELEASE_CONFIG.exists():
        fail("Unexpected variant-specific Firebase configuration in CI; use the root config.")

    try:
        if raw:
            data = json.loads(raw)
        elif encoded:
            data = json.loads(base64.b64decode("".join(encoded.split()), validate=True))
        elif ROOT_CONFIG.is_file():
            data = json.loads(ROOT_CONFIG.read_text(encoding="utf-8"))
        else:
            data = None
    except (ValueError, OSError, binascii.Error, UnicodeError):
        fail("Firebase configuration is not valid JSON/base64; check GitHub Actions secrets.")

    if data is not None:
        validate_real(data)
        ROOT_CONFIG.write_text(json.dumps(data), encoding="utf-8")
        configured(True)
        print("Firebase Android configuration validated.")
        return
    # Explicitly reject missing production configuration for packaging/publishing workflows.
    if raw or encoded or ROOT_CONFIG.exists():
        fail("Firebase Android configuration is empty or invalid.")
    if not args.allow_test_fixture:
        fail("Set GOOGLE_SERVICES_JSON (or GOOGLE_SERVICES_JSON_BASE64) in GitHub Actions secrets to publish an APK.")

    DEBUG_CONFIG.parent.mkdir(parents=True, exist_ok=True)
    DEBUG_CONFIG.write_text(json.dumps(fixture()), encoding="utf-8")
    configured(False)
    print("::warning::No Firebase Android configuration. Using a debug-only CI fixture for compilation and unit tests. No APK will be distributed.")


if __name__ == "__main__":
    main()
