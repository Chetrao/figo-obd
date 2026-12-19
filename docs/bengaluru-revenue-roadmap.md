# CarPulse | From a service decision to a business

**Bengaluru pilot · 60 seconds of a 10-minute capstone**
Use the four rows as clickable phases. Open on the service counter story. Keep pricing assumptions, experiments and Indian insurance references behind “Show evidence”. All dates are relative to pilot start. All prices and thresholds are proposals.

## The story to present

A second garage quotes ₹8,400 for a Figo. One line is ₹900 for an engine air filter. A bill from 800 km ago says it was replaced. The owner asks what changed and requests an inspection before approving. That ₹900 is **spend under review**. Count savings only after the owner confirms what changed on the final bill.

**Launch audience** · Bengaluru households managing older private cars across workshops. Test whether switching garages predicts demand better than owning multiple cars. The example is synthetic. [Open the case and competitor comparison](bengaluru-roadmap.md).

## Four phases

| Phase | What the owner can do | Who might pay | Decision before expanding |
|---|---|---|---|
| 0–3 months · Check a quote | Bring a manual and prior bills from any workshop. Ask what was replaced, inspect the cited page and challenge uncertain items. Keep records and due dates free. | Test ₹99 per household per month for assisted comparisons, chat and reports. | Invite 50 households with an upcoming service. Seek ≥30 who retrieve a relevant record and ≥5 who pay after the trial. Log false repeat alerts. |
| 3–6 months · Choose a workshop | On a due reminder, compare relevant shops in two neighbourhoods. View why each appears, request an itemised quote, choose what to share and confirm completion. | Pilot ₹999 per site per month for appointment and re-check tools. Separately test a flat ₹100 per completed booking. Never charge both in one test. | Start with 10 verified shops. Require ≥20 completed visits per 100 requests and review every disputed referral. Pause if paid status changes organic ranking. |
| 6–12 months · Verify distance | At renewal, opt in to review an odometer-based distance summary with coverage gaps. Correct it or decline. A participating insurer can offer mileage-based own-damage options. | Explore a fixed fee for an insurer technology pilot after legal review. Assume ₹0 insurance revenue in the base case. | Obtain written insurer approval. Test 50 vehicles over 90 days. Require ≥95% of vehicle periods within ±5% of verified odometer change. Count missing periods as failures. |
| 12–24 months · Test driving behaviour | Keep coaching private by default. Volunteers can examine how context, distance and sensor quality affect events per 100 km and dispute mistakes. | Explore an insurer-funded validation study. Any premium decision stays with the insurer under its applicable terms. | Run in shadow mode with no premium impact. Require separate driver consent, validated driver attribution, actuarial evidence, subgroup review and a dispute process before any pricing use. |

**What we build first** · A verified workshop directory and appointment flow. Insurance is conditional on evidence quality and an authorised partner. No raw trip sales, automatic risk surcharges or guaranteed discounts.

## Open the workshop flow

1. Verify shop identity, services, hours, pricing policy and complaint contact. For pollution testing, use the [official PUCC portal](https://puc.parivahan.gov.in/puc/) to check authorisation separately.
2. Rank by capability, distance, availability and verified service quality. Include independent options. Show paid placements separately, label them and explain the fee. Never tie payment to invoice value.
3. The owner previews an issue summary and selects a shop. Share only selected details after consent. Keep the manual, unrelated bills, registrations and trip history private.
4. The owner confirms the final job and invoice. Exclude cancellations, duplicates and disputed jobs from billable referrals. Track repeat visits for the same fault within 30 days. Never let a commercial relationship influence a safety response.

## Open the business case

| Illustrative monthly scenario | Amount |
|---|---:|
| 100 paying households × ₹99 | ₹9,900 |
| 10 workshop sites × ₹999 | ₹9,990 |
| Gross monthly revenue | ₹19,890 |
| AI usage at 100 households × 8 answers × ₹1 assumed per answer | −₹800 |
| Hosting, operations and support assumption | −₹8,000 |
| Balance before acquisition, taxes and development | ₹11,090 |

A hypothetical ₹1.2 lakh build cost takes about 11 months to recover **after reaching that steady state**. At 50 households and five sites, the corresponding monthly balance is ₹1,545. Replace ₹1 with measured model and retrieval costs. Include churn, acquisition, hardware, compliance and onboarding before forecasting profit. At ₹100 a completed booking, a shop needs 10 completions per month to match ₹999 subscription revenue. Test which option shops renew.

## Open the insurance evidence

- **Distance and behaviour are different products.** IRDAI’s [5 July 2022 motor circular, IRDAI/NL/CIR/Motor/136/07/2022](https://static.investindia.gov.in/s3fs-public/2022-07/NL%20Circular%20signed.pdf) introduced Pay As You Drive and Pay How You Drive as insurer offerings linked to motor own-damage cover. This is historical context. The [11 June 2024 General Insurance Master Circular, motor section, p. 12](https://caalley.com/irdai_mc/MC_General_Insurance_Business.pdf#page=12) addresses usage-based choices. Check the latest applicable insurer wording, eligibility, mileage limits, top-ups and claims conditions before launch. Do not promise any reduction in compulsory third-party premiums.
- **A technology contract needs its own review.** [Insurance Act 1938, section 40](https://www.financialservices.gov.in/sites/default/files/Act-Policies/2026-12/Insurance-Act--1938.pdf#page=56) restricts payment for soliciting or procuring insurance to regulated channels. Keep advice, distribution, quotes, policy sales and premium decisions with authorised parties. A fee tied to policies sold cannot be made compliant simply by renaming it. Review partner roles, outsourcing and data use with Indian counsel.
- **A shared car is a poor proxy for one driver.** A moved Bluetooth adapter, missing journeys or congested roads can distort scores. Check car identity and odometer coverage, exclude uncertain drivers and test comparable road conditions. Missing journeys must never imply low mileage. Braking to avoid a collision must never automatically count as recklessness.
- **Consent should be visible.** Show recipient, fields, purpose, duration, withdrawal, deletion and correction before transfer. Require separate permission from affected drivers. Declining must leave core functions available. Retain a consent record. Check the [DPDP Act commencement notification](https://www.meity.gov.in/static/uploads/2025/11/c56ceae6c383460ca69577428d36828b.pdf#page=2) and applicable rules at launch because commencement is phased.

**Closing line** · “Our first customer pays for a better-informed service decision. A workshop can pay for a confirmed appointment. An insurer pilot comes only after we can prove the data is reliable and the driver controls sharing.”

[Demo setup and Langflow workflow](../langflow/README.md)
