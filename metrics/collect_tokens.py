"""Sums the tokens and the estimated cost of Claude Code sessions, per phase and per agent.

Reads the session transcripts (JSONL) written by Claude Code: the main conversation and the
transcripts of its subagents (<session>/subagents/agent-*.jsonl). Each assistant message carries
its `usage`; streamed messages repeat the same message id, so only the last entry per id counts.

Usage:
    python metrics/collect_tokens.py --phases metrics/phases.json --out metrics/tokens.json
"""
import argparse
import glob
import json
import os
from collections import defaultdict
from datetime import datetime

TOKEN_FIELDS = ("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens", "output_tokens")
PRICE_FIELDS = {"input_tokens": "input", "cache_creation_input_tokens": "cacheWrite",
                "cache_read_input_tokens": "cacheRead", "output_tokens": "output"}


def parse_time(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def transcripts(session_file):
    yield "main", session_file
    session_dir = os.path.splitext(session_file)[0]
    for path in sorted(glob.glob(os.path.join(session_dir, "subagents", "agent-*.jsonl"))):
        agent = os.path.basename(path)[len("agent-"):-len(".jsonl")]
        meta = os.path.join(os.path.dirname(path), f"agent-{agent}.meta.json")
        if os.path.exists(meta):
            with open(meta, encoding="utf-8") as m:
                agent = json.load(m).get("agentType", "subagent") + ":" + agent
        yield agent, path


def assistant_messages(path):
    """The last usage entry of each assistant message, with its timestamp and model."""
    last = {}
    with open(path, encoding="utf-8") as lines:
        for line in lines:
            try:
                entry = json.loads(line)
            except json.JSONDecodeError:
                continue
            message = entry.get("message") or {}
            if entry.get("type") != "assistant" or "usage" not in message:
                continue
            last[message.get("id") or entry.get("uuid")] = (
                parse_time(entry["timestamp"]), message.get("model", "unknown"), message["usage"])
    return last.values()


def cost(model, usage, pricing):
    prices = pricing["models"].get(model)
    if prices is None:
        return None
    return sum(usage.get(field, 0) * prices[price] for field, price in PRICE_FIELDS.items()) / 1_000_000


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--phases", required=True)
    parser.add_argument("--pricing", default=os.path.join(os.path.dirname(__file__), "pricing.json"))
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    with open(args.phases, encoding="utf-8") as f:
        phases = json.load(f)
    with open(args.pricing, encoding="utf-8") as f:
        pricing = json.load(f)

    totals = defaultdict(lambda: defaultdict(lambda: defaultdict(int)))
    for phase in phases["phases"]:
        start = parse_time(phase["start"])
        end = parse_time(phase["end"]) if phase.get("end") else datetime.max.replace(tzinfo=start.tzinfo)
        for session in phases["sessions"]:
            for agent, path in transcripts(os.path.expanduser(session)):
                for time, model, usage in assistant_messages(path):
                    if start <= time < end:
                        bucket = totals[phase["id"]][f"{agent} ({model})"]
                        bucket["messages"] += 1
                        for field in TOKEN_FIELDS:
                            bucket[field] += usage.get(field, 0) or 0
                        bucket["costUsd"] += cost(model, usage, pricing) or 0

    report = {"pricing": pricing["source"], "assumptions": pricing["assumptions"], "phases": {}}
    for phase_id, agents in totals.items():
        report["phases"][phase_id] = {
            "agents": {name: {k: round(v, 4) if k == "costUsd" else v for k, v in values.items()}
                       for name, values in agents.items()},
            "totalCostUsd": round(sum(v["costUsd"] for v in agents.values()), 2),
            "totalOutputTokens": sum(v["output_tokens"] for v in agents.values()),
        }
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(report, f, indent=2)
        f.write("\n")
    print(json.dumps({p: (v["totalCostUsd"], v["totalOutputTokens"]) for p, v in report["phases"].items()}))


if __name__ == "__main__":
    main()
