"""Offline smoke test for the exported flow using lfx==1.14.1."""
import asyncio
import json
from pathlib import Path
from lfx.graph import Graph
from validate_sources import CarPulseEvidence


async def check():
    graph = Graph.from_payload(json.loads(Path("CarPulse.json").read_text()))
    sample = Path("example.json").read_text()
    result = await graph.arun(inputs=[{"input_value": sample}], types=["chat"], session_id="demo")
    answer = result[0].outputs[0].results["message"].text
    assert "[D1]" in answer and "62,000 km" in answer and "[D2]" in answer, answer
    print(answer)
    for invalid in [sample.replace("D2", "D1"), sample.replace("D1", "D9")]:
        try:
            CarPulseEvidence(input_value=invalid).validate()
        except ValueError:
            continue
        raise AssertionError("Invalid source ID accepted")


if __name__ == "__main__":
    asyncio.run(check())
