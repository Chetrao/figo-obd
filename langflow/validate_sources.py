from lfx.custom import Component
from lfx.io import MessageTextInput, Output
from lfx.schema.message import Message


class CarPulseEvidence(Component):
    display_name = "Check retrieved pages"
    name = "CarPulseEvidence"
    description = "Check the mobile shortlist and preserve its source IDs."
    icon = "BookOpen"
    inputs = [MessageTextInput(name="input_value", display_name="Question and phone extracts")]
    outputs = [Output(name="evidence", display_name="Evidence", method="validate")]

    def validate(self) -> Message:
        import json
        if len(self.input_value) > 30000:
            raise ValueError("Payload too large")
        data = json.loads(self.input_value)
        question = data["question"].strip()
        if not 1 <= len(question) <= 400 or not 1 <= len(data["guides"]) <= 5:
            raise ValueError("Need one question and one to five extracts")
        result = []
        for i, item in enumerate(data["guides"], 1):
            if item["id"] != f"D{i}" or not 1 <= len(item["text"]) <= 700:
                raise ValueError("Invalid source")
            result.append({"id": item["id"], "source": item["source"][:80], "text": item["text"]})
        return Message(text=json.dumps({"question": question, "guides": result}, ensure_ascii=False))
