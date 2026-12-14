# Luca's AI Usage for Milestone 4b

## Title

AI level up: chat-first request screen ("Smart assist") with listing matching and a drafted request form

**Status:** Accepted
**Decided by:** Luca (individual). Joint decisions with the team are marked **(joint)**.

---

## Context

Creating a request meant opening a blank form and filling in every field, even when a listing for the item was already on the marketplace.

For my AI level up, I wanted the Post a request screen to start as a chat bar. The student says what they need in plain English, then the app:

1. Looks through active listings for anything that matches, even loosely, and asks "Is this what you're looking for?"
2. **Yes:** leads them to the listing.
3. **No:** helps draft the request form.

The ClickUp tasks (Request Details and AI Chat Bar Start, Server-side AI request assistant, AI request draft with manual-form fallback, Test request lifecycle, expiry, search and AI flows) first assumed a hosted AI. While planning I decided against hosting one.

---

## Decision (AI Prompts & Outputs)

I used **Claude Code** (Claude desktop app, Claude Sonnet 5.5) as my main tool for this level up. It read the ClickUp tasks and the codebase, wrote the code and tests directly in the repository, and ran lint, the unit tests and the JS/wasm compiles. I reviewed the plan, ran the desktop app myself, tested the screen, and made the commit.

### Prompts

| # | Prompt | Output |
|---|--------|--------|
| 1 | **Main prompt.** Asked it to read the "AI level up" tasks in ClickUp. Described the flow: chat bar first, then a listing lookup with "is this what you're looking for?", yes leads to the listing page, no helps draft the request boxes. | Read the four ClickUp tasks and the request, listing and router code. It first planned a server-side AI, as the ClickUp tasks described. |
| 2 | Said I might not need an actual hosted AI. | Reworked the plan to run on the device, with no API key and no server route. |
| 3 | **Plan feedback, round 1.** Asked for typo understanding and plain-English understanding (example: "english book that is in course 2a thats less than 20 dollars"). | Rewrote the plan around a rule-based parser with typo tolerance. |
| 4 | **Plan feedback, round 2.** Sent a detailed review of the plan (see list below). | A full rewrite of the plan that addressed each point. I approved it. |
| 5 | Approved the plan. | Wrote `RequestAssist.kt` (parsing, matching, drafting), `RequestAssistTest.kt`, the chat stages in `CreateRequestScreen.kt`, and the `Router.kt` change. A transposed-letter typo ("calcualtor") first failed a test, so it fixed the distance check and raised the title typo score. Then lint, tests and the JS/wasm compiles passed. |
| 6 | Asked for the testing changes. It asked which I meant, and I picked running the app. | Said it could not sign in for me (the app points at the live server and needs a real login), and gave me a test script to run on desktop. |
| 7 | Sent a screenshot after testing "calc textbook": the match card filled the whole screen. | Changed the match cards to fixed 200dp-wide cards in a scrolling row. |
| 8 | Asked it to update the ClickUp tasks. | Rewrote the descriptions of the four tasks to match the on-device design. After I confirmed, it set four of them to Closed. |
| 9 | Asked for a lint pass and the PR description in our template. | Lint was clean. It filled in the PR text and left the level of effort for me. |
| 10 | Asked how to share the chat, then for it to be easily readable, including the plan and the changes. | Exported the transcript and converted it to a readable markdown file with the plans, my feedback and the plan edits. |

**Problems I raised in plan feedback round 2 (prompt 4):**

- No stopword list, so "need", "that", "is" would all count as keywords.
- Fuzzy matching would produce false positives ("book" matching "boot" or "cook").
- A number-only course code like "2a" would match "ENGL 12A" and "MATH 102A".
- "in 2 weeks" and "in 3d" would be read as course codes.
- Budget parsing had no rules for "20" with no unit, "free", or "cs135 under 40".
- My own listings would be suggested back to me.
- A single "Yes" button was ambiguous when 3 listings are shown.
- Saving Listing objects across a rotation would not work.
- It was not defined how to get back from the listing dialog.
- The plan did not say how stale or empty listings were handled.

---

## Key decisions

- **(Luca)** No hosted AI. Matching and drafting run on the device in shared code, so there is no API key, no server route, and no "AI unavailable" fallback. The "Server-side AI request assistant" task no longer applies.
- **(Luca)** Rule-based parsing instead of a language model: budget cues ("under", "for 20", "$20.50"), course codes ("cs135", "ENGL 2A", "course 2a"), category and subject words, a stopword list, and typo tolerance.
- **(Luca)** Matches are loose on purpose. A listing qualifies at a score of 3 or more, a single description-only word hit never qualifies, and being over budget only lowers the score.
- **(Luca)** Typos only count for words of 5 or more letters and only when there is no exact hit, so "book" does not match "boot". A number-only course code like "2a" matches "ENGL 2A" but not "ENGL 12A".
- **(Luca)** A user's own, sold and deleted listings are never suggested.
- **(Luca)** Tapping a match card opens the listing (the "yes"). There is a "None of these, draft my request" button, and Back returns to the previous step. Only the stage and the message are saved, and matches are recomputed.
- **(Luca)** The form is prefilled from what the student wrote. Anything they didn't say stays empty, and the existing validation is reused.
- **(Luca)** Editing a request still opens the plain form.
- **(Luca)** Shortcuts left as comments: English only, small alias lists, matching uses whatever listings are loaded when the student sends, and the system back button leaves the whole screen.
- **(Luca)** Not built: flagging similar active requests by the same student.
- **(joint)** Replace the hosted AI plan in ClickUp with the on-device version, and close the related tasks.

---

## Rationale

> I chose to do this part with AI because I had no clue the lengths of how in depth I needed to go. With all the detections for typos and other shit like that I couldnt possibly do it by myself.
---

## Consequences / AI Generation Limits

### AI-Generated Code

> **[MANUAL INPUT REQUIRED]** `20%`

Claude wrote the code for this level up (about 628 lines added in the "ai level up" commit: `RequestAssist.kt`, `RequestAssistTest.kt`, the `CreateRequestScreen.kt` chat stages and the `Router.kt` change). What I did:

- reviewed and rewrote the plan twice before any code was written
- ran the desktop app and tested the screen
- reported the oversized match card, which was then fixed
- updated the ClickUp tasks
- made the commit

AI level ups are excluded from the 50% limit, so this is reported separately from the rest of my code.

### Mistakes during the session

- The first plan assumed a hosted AI and had many gaps (no stopword list, false-positive fuzzy matching, number-only course codes matching the wrong listings, my own listings suggested back to me). All were caught in my plan review before any code was written.
- The first typo test failed because swapped letters count as two edits. The title typo score was also too low to qualify. Both were fixed and tested.
- The match cards first stretched to the full window width. I caught it on the desktop app and it was fixed.

### Verification

- **Verified by AI:** Claude ran the lint check, the shared JVM unit tests and the JS and wasm compiles. It did not run the app, because it cannot sign in to the live server.
- **Not verified by AI:** The full UI flow (match found, no match, skip, edit) was tested by me on desktop.

### Impact

Students describe what they need in plain English. They are shown matching listings first, and only draft a request if nothing fits. The request form arrives already filled in.

### Chat Transcript

Claude Code runs locally, so there is no share link. The full conversation is in `chat-readable.md` (and the raw export zip), which should be in this folder as well.
