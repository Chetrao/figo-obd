"""Single-user USB prototype. python tools/trip_relay.py, Ctrl+C to stop."""
import getpass
import hmac
import json
import os
import re
import secrets
import time
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.error import HTTPError
from urllib.request import Request, urlopen

INSTRUCTIONS = """Give a brief plain-English review of one car's read-only OBD data.
Answer in three short sections: What stood out, What remains uncertain, and
Questions for the mechanic. Cite the actual numbers and explain terms. Do not
invent readings or recommend repairs, clearing codes or driving through warnings.
Never certify roadworthiness or diagnose a part. Refer urgent concerns to a
qualified mechanic. Days 0 means all history. Rows are up to eight recent trips,
newest first. Missing signals or absent fault codes do not prove good health.
A code count means trips with that code, not distinct failures. Compare only
like-for-like readings. Peak temperature alone cannot prove overheating.
Temperatures are Celsius, voltRunMean is running voltage, trims are percentages,
fuel is estimated. Use no markdown. Keep under 180 words."""

TOTALS = set("days trips tripsWithDistance tripsWithFuel tripsWithCoolant lampChecked "
             "lampOnTrips codeScans km estimatedLitres peakC omittedCodes".split())
ROW = set("km litres peakC voltRunMean idleTrimMean cruiseTrimMean idleRpmMean".split())


def numeric(d, keys):
    return all(k in keys and type(v) in (int, float) and -1e9 <= v <= 1e9
               for k, v in d.items())


def valid(d):
    if not isinstance(d, dict):
        return False
    rows, codes = d.get("recentNewestFirst"), d.get("codeTripCounts")
    totals = {k: v for k, v in d.items() if k not in ("recentNewestFirst", "codeTripCounts")}
    if not numeric(totals, TOTALS) or totals.get("days") not in (0, 1, 7):
        return False
    if type(d.get("trips")) is not int or d["trips"] < 1:
        return False
    if not isinstance(rows, list) or len(rows) != min(8, d["trips"]):
        return False
    for row in rows:
        if not isinstance(row, dict) or type(row.get("checkEngineSeen", False)) is not bool:
            return False
        if not numeric({k:v for k,v in row.items() if k != "checkEngineSeen"}, ROW):
            return False
    return isinstance(codes, dict) and len(codes) <= 24 and all(
        re.fullmatch(r"(stored|permanent|pending)_[PCBU][0-3][0-9A-F]{3}", name)
        and type(n) is int and 0 < n <= d["trips"] for name, n in codes.items())


def explain(summary, key):
    body = {"model": "gpt-4.1-mini", "instructions": INSTRUCTIONS,
            "input": json.dumps(summary, allow_nan=False), "store": False,
            "max_output_tokens": 480}
    req = Request("https://api.openai.com/v1/responses", json.dumps(body).encode(),
                  {"Content-Type": "application/json", "Authorization": "Bearer " + key})
    with urlopen(req, timeout=32) as response:
        result = json.load(response)
    if result.get("status") != "completed":
        raise ValueError("Incomplete report")
    text = "\n".join(c["text"] for item in result["output"] if item.get("type") == "message"
                     for c in item["content"] if c.get("type") == "output_text").strip()
    if not text:
        raise ValueError("Missing report")
    return text


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def setup(self):
        super().setup()
        self.connection.settimeout(6)

    def reply(self, status, text=""):
        data = json.dumps({"report": text}).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        s = self.server
        if self.path != "/analyse" or self.headers.get("Origin") is not None:
            return self.reply(403)
        if time.monotonic() > s.until or s.remaining <= 0 or s.failures >= 6:
            return self.reply(429)
        if not hmac.compare_digest(self.headers.get("Authorization","").encode(), s.auth):
            s.failures += 1
            return self.reply(401)
        try:
            n = int(self.headers.get("Content-Length", "0"))
            if not 0 < n <= 8192 or self.headers.get_content_type() != "application/json":
                return self.reply(400)
            data = json.loads(self.rfile.read(n))
            if not valid(data):
                return self.reply(400)
        except (ValueError, RecursionError):
            return self.reply(400)
        s.remaining -= 1
        try:
            report = explain(data, s.key)
        except HTTPError as e:
            return self.reply({401: 503, 403: 503, 429: 429}.get(e.code, 502))
        except (OSError, ValueError, KeyError, TypeError):
            return self.reply(502)
        return self.reply(200, report)


def server(key, pin, port=8765):
    s = HTTPServer(("127.0.0.1", port), Handler)
    s.key, s.auth = key, ("Bearer " + pin).encode()
    s.remaining, s.failures, s.until = 5, 0, time.monotonic() + 1800
    return s


if __name__ == "__main__":
    token = os.environ.get("OPENAI_API_KEY") or getpass.getpass("OpenAI API key (hidden for this session): ")
    if not token.strip():
        raise SystemExit("No key supplied.")
    code = f"{secrets.randbelow(100000000):08d}"
    with server(token.strip(), code) as relay:
        print(f"CarPulse relay code {code} | 30 minutes | up to 5 paid attempts | Ctrl+C to stop")
        try:
            relay.serve_forever()
        except KeyboardInterrupt:
            pass
