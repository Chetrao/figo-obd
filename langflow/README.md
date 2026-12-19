# CarPulse document chat

## Class demo in 90 seconds

1. On Android 0.6.0-test.32 or a later build containing this work, open **Car file → Chat with manual & service records → Try a synthetic Figo example**. The sample has no connection to your real car. Tap **Find evidence**.
2. Ask “Was the air filter replaced?” Read the bill date and odometer. Then ask “Was the gear oil changed?” Point to the distinction between inspected and changed. Ask “Which brake pads?” to show missing evidence. Each turn searches afresh. Repeat the part name in follow-ups.
3. Tap **Explain with AI or Langflow** only when you want an external answer. Check all extracts first. The default OpenAI route uses the app's existing AI settings and may incur charges. Alternatively choose **Use my Langflow server** below. Offline search needs neither a server nor a key.
4. For real documents, exit the example and check the active vehicle. Choose **Add or manage owner manual**, select a text PDF for that vehicle and confirm the variant. Return to chat after import. Add one redacted text PDF or UTF-8 TXT bill at a time under **Manage sources**. Existing service entries also participate. Scans need OCR or a typed entry. Chat bill imports do not change maintenance dates or the seller report. Keep the originals.

Use synthetic data on publicly signed test builds. Use a privately signed owner build and a trusted server for sensitive records. This screen blocks Android screen capture. For a presentation, show the synthetic question in the Langflow Playground if screen mirroring is blank.

## How retrieval works

- **Index on the phone** — PDF text extraction preserves pages. The active manual is split into sections, warnings and tables with owner, vehicle and edition scope. The manual retriever checks model fit, weak matches and conflicting values. Imported bill text is encrypted separately per vehicle. Bill searches use overlapping text windows and keyword matching.
- **Retrieve per question** — The phone displays up to five excerpts including source IDs and PDF page numbers. Manual information describes guidance. Only the service record can support a claim about a completed repair. This uses local lexical retrieval. There is no fine-tuning, hosted vector database or upload of the entire library.
- **Answer** — If approved, send the question and displayed shortlist to one provider. OpenAI generates a response using the existing app client. The optional Langflow graph checks the IDs, then extracts sentences by default. Enable a local model on the server to generate a synthesis. The app checks reference IDs. A valid ID alone cannot establish factual accuracy. Always inspect the source. Never use a chat answer as clearance to drive.

## Connect your Langflow instance

1. Download [CarPulse.json](CarPulse.json) using GitHub’s raw download. Import into a compatible Langflow workspace that permits custom Python components. Review [validation](validate_sources.py) and [answer logic](cite.py) before use. The exported graph uses LFX 1.14.1.
2. In Playground paste the entire [synthetic input](example.json) as a single message. The four nodes are **Chat Input → Check retrieved pages → Answer with references → Chat Output**. Expect the 62,000 km replacement line and a guide quote tagged D1 and D2. Default mode requires no paid calls.
3. Optional generation requires Ollama in the same network namespace as Langflow. Set the **Local Ollama model** field to an installed model name and save. The component calls the loopback server at port 11434. Leave it blank to run the extractive demo. Generated text with invalid references falls back to quotations.
4. Use a protected HTTPS deployment you control. In Android enter the exact run URL in the form `https://your-host/api/v1/run/FLOW_ID` and a dedicated Langflow key in the masked field. Never enter an OpenAI key in that field. The app keeps these settings only while the chat screen stays open. Each request has a fresh session ID. Message storage is disabled on both flow nodes. Review server tracing, logs and retention independently.
5. Select **Send to Langflow**. If the request fails, the local extracts remain available. Do not put an API key in a URL, slide or repository.

## Reproduce the offline test

From this folder in a Python 3.12 virtual environment, install `lfx==1.14.1` and run `python test_flow.py`. It reloads the actual exported graph, checks both citations and verifies that invalid IDs are rejected. To regenerate the JSON after modifying either component, run `python build.py` first.

The synthetic test verifies the local graph and source handling. The remote HTTPS path, live model responses, real Figo documents and vehicle hardware need separate checks.
