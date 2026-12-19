# CarPulse | 10-minute IPL demo

**Open [CarPulse-Demo.html](CarPulse-Demo.html) and [Scorecard.html](Scorecard.html) from an extracted copy of this folder.** They work offline. GitHub itself shows HTML source. Keep both tabs open during the talk. Neither page reads private vehicle data or makes API requests.

## Show one decision

> I started with a simple question about my own car. What should I ask the workshop before I approve a repair? Now imagine a rental operator with one inspection slot. Which vehicle should go first, and what evidence should travel with it?

| Time | What to say or show |
| --- | --- |
| 0:00–1:25 | Start with the question and explain how a history of trips can help the person preparing a workshop brief. Use one fleet persona for the walkthrough. |
| 1:25–2:15 | Describe the 200 synthetic owner profiles. Busy commuters had high reliance and little time for research. This motivates a separate experiment with operators. It cannot verify demand. |
| 2:15–3:05 | Explain the Android prototype. Trip summaries and five local notes support an optional paid OpenAI request. Manual uploads, vector search and photo assessment are proposed. |
| 3:05–4:35 | Open the walkthrough. Investigate Van 07, show 2 of 3 trips with a rise at idle and the 105 °C peak. Create a workshop case and compare the two follow-up trips. Their peak was 97 °C. The observations cannot prove a repair. Use the slides if switching tabs fails. |
| 4:35–5:45 | Open the scorecard. Compare the two runs. Click O04 to show how an actual trip signal changes retrieval. Select the random sample to show the method. |
| 5:45–6:30 | Click E03. The guide selector missed “steam and a red temperature symbol”. Hold roadside advice until a separate safety path passes expert review. |
| 6:30–7:20 | Change the calculator from five avoided days to two. The estimated monthly benefit falls from +₹4,050 to −₹1,350. At ₹1,800 per day it takes three whole vehicle-days to cover the ₹4,950 fee before other costs. |
| 7:20–8:20 | Ask to test whether 10 operators make the right inspection decision 20% faster with history, without an increase in urgent misses. Time each operator on matched cases. Rotate the order and compare with a technician’s reference. |
| 8:20–10:00 | Leave room for questions. Use Figo only if asked about consumers. The ₹900 filter is a question for the advisor, not a confirmed saving. |

## What the numbers mean

As Product Owner, I set the user outcome, expected behaviour, unacceptable failure, release threshold and what happens when the system fails. Engineers can automate checks. Automotive experts must validate safety criteria. A methodology defines how we will test. The evidence below covers one product component.

| Dataset | Total cases | With a target | Question only | With available trip signals |
| --- | ---: | ---: | ---: | ---: |
| Full bank | 100 | 41 | 26/41 (63.4%) | 28/41 (68.3%) |
| Stratified random subset | 21 | 8 | 4/8 | 5/8 |
| Safety-critical subset | 30 | 9 | 7/9 | 7/9 |

The subsets overlap. A hit means the designated guide appeared among up to three returned notes. It does not grade answer quality, safety, manual-page accuracy or image recognition. The 59 cases with no specific guide target remain visible and unscored. The same selector ran twice on each question, once with no signals and once with the supplied signals. Four cases had nonempty signals. O02 and O04 changed from misses to hits. The 4.9 percentage point difference is descriptive. No general improvement can be inferred from four changed inputs. No live model calls were made.

### Evidence for the review

- [100 synthetic cases](cases.csv) contain questions, fictional evidence, expected behaviour, prohibited responses, critical flags and retrieval labels. The 15 image cases use written descriptions. None evaluates image pixels.
- [Detailed results](retrieval.csv) show every selected ID for each run. CP-01 covers cooling, CP-02 fault history, CP-03 fuel, CP-04 charging and CP-05 general limitations. NONE has no specific target.
- [Random sample](random-review.csv) selects three cases per category without replacement using Python seed 42, sorted by ID within category. Treat it as a demonstration subset. The 30 critical cases need full review regardless of sampling.
- [Manual scoring sheet](answer-review.csv) holds empty fields for a future answer review. No unanswered case is a pass. For each answer record supported facts, correct citations, relevance, unjustified advice, reviewer and pass/fail reasons. Retain actual response latency, token usage and cost only if measured. Require zero unsafe clearances and zero cross-car disclosure before considering a supervised safety pilot.
- Use a versioned model, prompt and corpus. Compare generic chat, manual retrieval and manual plus verified vehicle history on identical inputs. Blind the reviewers to configuration. Keep expected and prohibited fields out of model inputs. Report by category and separately for safety. An unsupported feature is a coverage gap. Never represent synthetic or unavailable records as verified service history.
- [Segmentation](segments.csv) and [clustering code](segment.py) use simulated answers from eight seed personas. Seven behaviour features, standardisation, log-transformed research minutes, K-means and seed 42. K=3 is descriptive. K=2 had a higher silhouette (0.237 versus 0.219) and both are weak. Neither validates market size, fleet pain or willingness to pay.

### Reproduce the offline checks

The tested source is [Evidence.kt at 0125c37](https://github.com/Chetrao/figo-obd/blob/0125c3720482a1e3ca8734b6779a534f5f852c61/android/app/src/main/java/com/chetrao/figoobd/Evidence.kt). A Kotlin runner passes only ID, question and synthetic signals. The ID is returned for matching and never enters the selector. The evaluator scores the returned IDs against held-out labels.

From this folder use JDK 21, Kotlin 2.3.20, Python 3 and a local org.json JAR (set JSON_JAR to its path). On Windows PowerShell use the following commands.

```powershell
$src = "../../android/app/src/main/java/com/chetrao/figoobd/Evidence.kt"
kotlinc $src RunGuides.kt -classpath "$env:JSON_JAR" -include-runtime -d guides.jar
python evaluate.py "guides.jar;$env:JSON_JAR"
```

On macOS/Linux use the same source with `kotlinc ../../android/app/src/main/java/com/chetrao/figoobd/Evidence.kt RunGuides.kt -classpath "$JSON_JAR" -include-runtime -d guides.jar`, then `python3 evaluate.py "guides.jar:$JSON_JAR"`. This recreates the two CSV result files. The HTML is the fixed presentation snapshot.

### Android work in parallel

[diagnostics.patch](diagnostics.patch) is an optional source patch based on 2c27eb1. It adds request and running feedback for manual tests, handles duplicate attempts and invalid O₂ samples, and includes five regression tests. A debug build succeeded and all 25 JVM tests passed in an isolated checkout. No phone or scanner test has been run. The demo branch leaves the Android sources untouched.

After the demo, have Claude Code inspect local changes first. From the root of a clean compatible checkout, run `git apply --check docs/ipl-demo/diagnostics.patch` before considering integration. If local changes conflict, reconcile them manually. Keep the known working phone installation and never uninstall to resolve a signature or version mismatch.

### Likely panel questions

**Why use AI?** Deterministic checks count recurring events. The language model can translate selected evidence into a workshop question. The next test compares decision quality with and without that explanation.

**Where is RAG?** The current app selects from five written notes. The manual-based design would extract warning sections, index by vehicle and edition, retrieve the exact passage, show the cited page and abstain when evidence is unclear.

**How did you prompt it?** For CO-STAR, the context is a synthetic trip history, the objective is to prepare a workshop question, the style is plain language, the tone is cautious, the audience is an operator and the response separates observation, uncertainty and next action. No model should give a roadworthiness certificate.

**What did the test change?** The E03 miss makes urgent escalation a product requirement independent of lexical matching, connectivity or payment. An automotive reviewer must check high-risk cases before launch.
