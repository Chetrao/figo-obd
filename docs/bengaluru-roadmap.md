# CarPulse Bengaluru roadmap

[Start the Android demo in Claude Code](bengaluru-ui-brief.md) · [Ownership and pricing experiments](ownership-case.md) · [Existing Android behaviour](trip-review.md)

**Bengaluru launch · Karnataka, India.** “The workshop has quoted ₹8,400. What has already been done, and what should I ask before approving?” Start with households maintaining older, Karnataka-registered private cars across workshops. Test whether switching garages predicts this need better than the number of cars owned.

## The service counter demo

**Synthetic demo · 14 Dec 2026.** A Bengaluru household has a Ford Figo and a second car. On 2 Nov, a Jayanagar workshop recorded “air cleaner element replaced”, “gear oil inspected” and “wheel alignment recommended” at 62,000 km. Six weeks later, at 62,800 km, an HSR Layout workshop quotes ₹8,400 for the Figo. The owner opens the original invoice alongside each item.

| What the owner sees | What CarPulse should do |
| --- | --- |
| Engine air filter · ₹900 | Flag a possible repeat. Show the original wording, any part number and 800 km since replacement. Ask why replacement is recommended again. An engine filter and cabin filter are different parts. |
| Gear oil · ₹2,400 | Show the recorded inspection. Preserve the last confirmed change date. Ask for the correct variant’s service schedule before calculating a deadline. |
| Wheel alignment · ₹1,100 | Show the earlier recommendation. Ask for a measurement or recent tyre work. Let the owner approve, defer or request clarification. |
| Other scheduled work · ₹4,000 | Show the remaining quoted work separately. The owner can request an itemised breakdown. No repeat detected does not establish necessity. |

When the final bill arrives, match each item to the estimate, highlight changes and update only confirmed work. If the original symptom returns, reopen the same case with the invoice and applicable warranty evidence. Track what the owner clarified or corrected. A flagged quote line by itself is not a saving.

## What the market already covers

| Public evidence | Product implication |
| --- | --- |
| [Fuelio](https://play.google.com/store/apps/details?id=com.kajda.fuelio&hl=en_IN) lists partial fills, multiple vehicles, full-tank calculations and date or odometer reminders. [Drivvo](https://www.drivvo.com/en/) tracks cost per kilometre and service history. | A better test is whether the owner can recover from a missed fill without corrupting mileage. |
| [Park+](https://parkplus.io/) advertises insurance and PUCC reminders. [Parivahan](https://puc.parivahan.gov.in/puc/) offers a centre list and certificate history. | Help owners finish renewal, including a failed test and retest. A nearby map result alone cannot establish authorisation. |
| [Maruti Suzuki Connect](https://www.marutisuzuki.com/corporate/technology/suzuki-connect) offers trip history, driving scores and vehicle alerts. [FIXD](https://www.fixdapp.com/) markets multi-vehicle OBD monitoring. | Try a personalised experiment that shows what improved and how reliable the comparison is. |
| [Jerry](https://jerry.ai/) markets symptom guidance and service reminders informed by past work. [CarAdvise](https://caradvise.com/) supports itemised repair approvals. | A chatbot and a quote screen each have precedents. Test the value of comparing an independent garage’s estimate with the owner’s past evidence. |
| [CARFAX Car Care](https://www.carfax.com/Service/) offers automatic service history and explains its dependence on supplied records. [Simply Auto](https://simplyauto.app/) offers receipts and multi-driver sync. | Give every service item a visible source, an uncertainty state and a way to correct it. |
| [Samsara](https://www.samsara.com/products/telematics/fleet-maintenance) advertises invoice scanning, grouping work into one visit and warranty management. [Drivvo Fleet](https://www.drivvo.com/en/fleet-management/) supports driver checklists and per-vehicle pricing. | Fleet expansion requires accountability and downtime measurement. A list of cars alone is a household feature. |

**Customer signals.** A [Simply Auto review from 2 September 2025](https://play.google.com/store/apps/details?id=mrigapps.andriod.fuelcons&hl=en_IN) describes failed multi-driver sync. A [CARFAX review from 16 September 2026](https://play.google.com/store/apps/details?id=com.carfax.mycarfax&hl=en_US) describes difficulty retaining records after changing phones. Treat these as failure scenarios to test. They cannot establish prevalence or willingness to pay in India. Vendor descriptions establish advertised functionality only.

## What changes from the current app

[CarPulse 0.5 test build](https://github.com/Chetrao/figo-obd/blob/3babc352b7c370cc869d462161670ed1c6407ccd/docs/trip-review.md) already has local vehicle files, a bill draft, reminders, trip summaries, workshop comparisons, payment sharing, nearby searches, seller reports and an offline demo. The following 25 flows describe target behaviour. Some steps reuse those functions. New steps are proposals for validation.

**Product rule.** Keep a separate record for each vehicle, visit and line item. Each item carries the original text, component, action, date, odometer, amount, supporting page and confirmation status. AI may suggest a match. Only reviewed evidence changes a maintenance clock. A correction must be reversible.

## First release priority

### 1 From estimate to verified work

| Owner situation | Proposed flow and completion condition |
| --- | --- |
| 01 · I changed garages | Import old bills in any order. Match vehicle and page, detect duplicate copies and flag conflicting odometers. Keep uncertain matches in review. Re-importing the same bill adds no work or cost. |
| 02 · My quote repeats an old job | Match part aliases and part numbers. Show prior date, mileage, work type and original line. A near match becomes a question for the workshop. A different component stays separate. |
| 03 · Two estimates differ | Compare like-for-like parts, quantities, labour, tax and warranty. Separate optional jobs. If one quote omits labour, mark the total comparison incomplete. The owner sees what each quote covers. |
| 04 · The workshop called about extra work | Record the revised item, reason, amount and owner decision. Keep the original quote. On receipt, flag unapproved additions and approved work missing from the bill. Count a package total only once. |
| 05 · The same symptom came back | Reopen the issue, link the original repair and surface printed warranty terms. Compare appropriate readings before and after. Ask whether the symptom returned. Keep the outcome unknown when the evidence is insufficient. |

### 2 One household with several cars

| Owner situation | Proposed flow and completion condition |
| --- | --- |
| 06 · I rarely drive my second car | Use the confirmed service date and odometer with the correct manual or an owner-set interval. Show the earlier deadline and why it fired. An unknown previous change requires history review. |
| 07 · The adapter moved between cars | Detect an unexpected vehicle or implausible odometer jump. Ask for confirmation before assigning the trip. On correction, recalculate both vehicles’ totals and deadlines. |
| 08 · A family member drove without logging | Compare a new dashboard photo or receipt against estimated mileage. Record the unexplained distance separately. Recalculate mileage deadlines without inventing trip data or attributing driving behaviour. |
| 09 · Two people handle the same errand | Assign the renewal to one person. Allow a limited task share, confirmation and receipt upload. Resolve simultaneous updates before closing it. Avoid sharing unrelated trip data. |
| 10 · My phone changed | Preview a restore by vehicle, record count, missing attachments and duplicates. Reconcile with the old device before deleting anything. Keep the original export usable and exclude API credentials. |

## Next owner workflows

### 3 Fuel and driving costs

| Owner situation | Proposed flow and completion condition |
| --- | --- |
| 11 · A payment looks like fuel | Share a message or receipt and select the car. Check for a duplicate transaction, refund or mixed purchase. For ₹2,000 including ₹200 of groceries at ₹100/L, suggest 18 L only after confirming the split. Keep the price source and date. |
| 12 · I forgot a fill | Let the owner enter “fill happened, litres unknown”. Keep recorded spend, exclude the affected interval from measured economy and show exactly which future full fills will restore it. A later receipt can repair the interval. |
| 13 · I paid in cash | When supported, compare stable fuel-level readings across parked sessions. A sustained increase can trigger a single optional prompt. Suppress repeat prompts after dismissal. Never create a purchase from a sensor change alone. |
| 14 · My commute got expensive | Separate pump price, distance and fuel consumed per kilometre. Compare days of similar length and speeds. A higher price with unchanged consumption should explain cost without raising a mechanical alert. |
| 15 · Can I lower my idle cost? | Show stationary consumption, then let the owner tag a recurring pickup wait or traffic delay. Suggest one safe experiment, such as changing pickup timing. Compare the next five similar trips. Exclude poor coverage and show a possible saving separately from an observed reduction. |

**Bengaluru traffic example.** At an illustrative 0.9 L/hour and ₹100/L, two avoidable minutes of a parked pickup wait would cost ₹3. Show the assumption and let the driver confirm whether the wait was avoidable. OBD alone cannot establish signal timing, safe shutdown or actual savings. Keep coaching for after the trip. [Google Play restricts SMS access](https://support.google.com/googleplay/android-developer/answer/10208820?hl=en). Use Android’s share sheet or receipt capture.

### 4 Problems and renewals

| Owner situation | Proposed flow and completion condition |
| --- | --- |
| 16 · My high beam failed | Capture which side, when it started and whether other lights work. Explain generic OBD coverage. Separate manual guidance from model-matched owner anecdotes. Offer an auto electrician, then record the confirmed repair and the owner’s functional check. |
| 17 · My car runs hot only in traffic | Compare warm stationary segments across comparable trips. Show dates, duration, peak and missing data. Create a workshop question with the evidence. Follow vehicle warnings immediately. Never require another drive to reproduce an unsafe condition. |
| 18 · My PUC test failed | Keep the failure and prior certificate in history. Show “Retest needed”, offer Karnataka verification and close only after the owner confirms a new passing certificate for this car. |
| 19 · I renewed insurance early | Track third-party and own-damage cover separately. Save each future policy alongside the active one. Check vehicle, start and end dates for a gap or overlap. Activate it on the effective date and retire the old reminder. Keep the previous policy accessible for claims. |
| 20 · I need a provider | Start from the task. Distinguish a routine booking from roadside assistance. Check area, opening hours, vehicle fit, authorisation where relevant and existing coverage. Record contact, appointment and outcome separately. Label any paid placement. |

**Bengaluru demo · PUC expires in 7 days.** The synthetic Figo’s RC shows Karnataka, private use, diesel and BS IV. Its Pollution Under Control certificate says “Valid until 21 Dec 2026”. A failed test opens a retest task. A certificate for the other car leaves the task open. Confirming a passing Figo certificate valid until 18 Dec 2027 replaces only the Figo reminder. Reset restores the original example.

### Bengaluru launch rules

Use the RC’s registration state and vehicle class, the applicable fuel and emissions standard, and the dates on the specific document. Bengaluru determines nearby search results. Visiting the city does not turn an out-of-state vehicle into a Karnataka registration.

| Record | Decision in the app |
| --- | --- |
| PUC for private petrol and diesel cars | Central Motor Vehicles Rules 1989, Rule 115(7), uses one year from first registration for the initial requirement. The [Karnataka circular of 2 July 2020, page 1](https://transport.karnataka.gov.in/storage/pdf-files/BS%20-4%20PUC%20validity%20circular.pdf) describes six months generally and twelve months for BS IV and BS VI after issue. Use the certificate’s actual date. Flag missing or conflicting information for verification. Never infer the standard from model year or issue a certificate in the app. |
| Testing centre | Offer the [official centre list](https://puc.parivahan.gov.in/puc/views/PUCCenterList.xhtml) where supported. Karnataka was absent in the state list checked for this brief. Offer [Karnataka Transport contacts](https://transport.karnataka.gov.in/2/contact-us/en) and a user-initiated area search. Mark map results “Authorisation unverified”. A booking or payment keeps the renewal open. |
| Registration certificate (RC) | For an ordinary private non-transport car the initial RC generally lasts 15 years under section 41(7). Track its printed expiry and subsequent renewals. Offer [VAHAN](https://vahan.parivahan.gov.in/vahanservice/vahan/ui/statevalidation/homepage.xhtml). Do not add a generic annual inspection or merge a service reminder with an RC renewal. |
| Motor insurance | Section 146 generally requires third-party cover for use in public places. [IRDAI’s policyholder guide](https://policyholder.gov.in/motor-insurance) explains why own-damage cover can expire earlier. A valid own-damage entry must never clear a missing third-party warning. |
| Driver and transport records | A driving licence belongs to the person. In a later transport pilot, track fitness under section 56 and permits where applicable under section 66 by vehicle class, use and actual document. Keep these tasks separate from private-car maintenance. |

**Before public launch.** Recheck the [Motor Vehicles Act 1988](https://transport.delhi.gov.in/sites/default/files/Transport/generic_multiple_files/mv_act_1988.pdf), current central amendments and Karnataka notices with the relevant RTO. Record the source and review date for every rule. For unsupported classes or conflicting dates show “Verify document”. Avoid claims of government verification, roadworthiness, grace periods or fines.

## Expansion after owner validation

### 5 Resale and commercial operations

| Owner or operator situation | Proposed flow and completion condition |
| --- | --- |
| 21 · A buyer asks for maintenance proof | Generate a date-bounded timeline. Distinguish invoice-backed, owner-entered and unknown periods. Redact names, contact details, locations and free text. Preview the exact share. Never imply a certified inspection. |
| 22 · I sold one of three cars | Export only transferable records for that vehicle. Archive it, silence reminders, remove the adapter assignment and revoke any shared access. Keep a private copy without exposing the other cars. |
| 23 · A workshop receives a car | Accept a consented brief, record the technician’s finding and link estimate changes to approval. Return a structured invoice with service and warranty dates. Reconcile it against the owner’s record before marking the visit complete. |
| 24 · A rental vehicle changes drivers | Capture checkout odometer, open defects and dated photos. Compare at return. Flag differences for human review. Missing evidence cannot establish who caused damage. |
| 25 · A fleet has one open workshop slot | Prioritise safety restrictions, overdue inspections, repeat issues and availability. Assign one vehicle, bundle compatible work and record out-of-service hours through return to use. Missing telemetry stays unknown. |

For buses, lorries and equipment, validate adapter protocol, duty cycle and hour-meter availability for each vehicle class before adding sensor-based claims. Manual service records can work independently of those integrations.

## How to validate the business case

**Capstone question.** Does showing the exact prior invoice line improve an owner’s ability to spot a questionable charge without encouraging them to reject justified work?

1. **Segment by behaviour.** Collect garage changes, number of vehicles, annual kilometres, receipt availability, missed tasks and repeat complaints. Compare frequent garage switchers, low-use households and high-use operators. If using synthetic data, exclude willingness to pay from clustering and test sensitivity to different assumptions. Simulated segments cannot prove demand.

2. **Run a controlled task.** Create 30 labelled synthetic quote and invoice pairs covering duplicate work, legitimate repeats, similar part names, unreadable pages and wrong vehicles. Counterbalance which examples people see with a plain history versus a linked explanation. Measure correct questions, false flags, review time and unjustified rejection of necessary work.

3. **Set a decision rule before testing.** Proposed prototype gates are at least 90% precision on possible-repeat flags with at least 70% recall, zero wrong-car updates and no automatic reset from inspection-only lines. Report raw counts. A miss on a safety condition keeps the affected action manual.

4. **Use retrieval where evidence matters.** Index invoice lines with vehicle, date, component, action and page. Filter by vehicle before matching aliases or semantic similarity. Retrieve the exact relevant manual passage for the market and variant. Show both sources. Treat forum posts separately. If evidence conflicts, ask a question and leave the task open.

5. **Measure value honestly.** Count only owner-confirmed corrections for equivalent work. Exclude postponed repairs. Subtract the user fee to estimate owner benefit. Separately model provider margin after document processing, model calls, storage, support and payment fees. Compare payment per reviewed estimate with an annual household plan. Free reminders and export make it easier to build a trustworthy history.

**First screen to prototype.** In Garage → Capstone demo, add a Bengaluru household example. Show “Review ₹8,400 estimate” and “PUC due in 7 days” together. The user can open evidence, take an action and see exactly which record changed. Keep the Van 07 demo and pricing calculator available.
