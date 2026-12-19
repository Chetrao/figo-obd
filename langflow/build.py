"""Rebuild with lfx==1.14.1 from this directory."""
import json
from pathlib import Path
from lfx.components.input_output.chat import ChatInput
from lfx.components.input_output.chat_output import ChatOutput
from lfx.graph import Graph
from validate_sources import CarPulseEvidence
from cite import CarPulseAnswer

start = ChatInput(should_store_message=False)
checked = CarPulseEvidence().set(input_value=start.message_response)
answer = CarPulseAnswer().set(input_value=checked.validate)
end = ChatOutput(should_store_message=False).set(input_value=answer.respond)
flow = Graph(start=start, end=end).dump(name="CarPulse manual and service chat")
for node in flow["data"]["nodes"]:
    types = ["ChatInput", "CarPulseEvidence", "CarPulseAnswer", "ChatOutput"]
    node["position"] = {"x": 450 * types.index(node["id"].split("-")[0]), "y": 100}
Path("CarPulse.json").write_text(json.dumps(flow, ensure_ascii=False, indent=2) + "\n")
