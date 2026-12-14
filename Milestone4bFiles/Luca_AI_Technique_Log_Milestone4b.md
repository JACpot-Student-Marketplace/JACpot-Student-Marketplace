# AI Technique Log (Possibility 1: Per-challenge)

## Challenge / context

Level up: turn the Post a request screen into a chat. The student says what they need in plain English, the app looks for loosely matching listings ("Is this what you're looking for?"), and if none fits, it drafts the request form. Covers the ClickUp tasks Request Details and AI Chat Bar Start, Server-side AI request assistant, AI request draft with manual-form fallback, and Test request lifecycle, expiry, search and AI flows.

## AI tool(s)

Claude Code (Claude desktop app, Claude Sonnet 5.5) for reading the ClickUp tasks and the codebase, planning, writing the code and tests, running lint, tests and compiles, and updating ClickUp. No other AI tool was used.

## Prompting approaches used

- ☐ Zero-shot
- ☐ Few-shot
- ☑ Structured prompting
- ☑ Multi-step prompting
- ☑ Reasoning/decomposition
- ☐ Knowledge generation
- ☐ CoT/reasoning
- ☐ Prompt chaining
- ☐ Meta-prompting
- ☐ Self-consistency

## Prompt elements used

- ☑ Goal
- ☑ Context
- ☑ Requirements
- ☑ Constraints
- ☑ Examples
- ☐ Output format

## Iteration / adaptation

The first plan assumed a hosted AI, as the ClickUp tasks said. I told Claude I might not need one, so it re-planned for on-device logic. I then rejected the plan twice: first asking for typo and plain-English understanding (example sentence "english book that is in course 2a thats less than 20 dollars"), then with a detailed review of gaps (no stopword list, "book" matching "boot", "2a" matching "ENGL 12A", "in 2 weeks" read as a course, budget edge cases, my own listings suggested back to me, an ambiguous Yes button, state saved across rotation). Each point went into a rewritten plan before any code. After the code was written, a typo test failed (swapped letters counted as two edits) and the typo score was too low to qualify a match, so both were fixed. After testing on desktop, the match card filled the whole screen, so I asked for normal-sized cards.

## Verification

Claude ran the lint check, the shared JVM unit tests (12 new tests in `RequestAssistTest`) and the JS and wasm compiles. I tested on the desktop app myself: typed "calc textbook", saw the matches, and found the oversized card. I read the ClickUp task changes before they were closed. The full manual pass (match found, no match, skip, edit) is still mine to finish.

## AI output

- ☑ Used essentially as generated
- ☑ Modified (through follow-up prompts: plan rewrites, the typo fixes and the card size)
- ☐ Used as reference/ideas
- ☐ Rejected (the first plan, with the hosted AI, was rejected before any code)

## Code impact

Approx. ___% of assignment code (the "ai level up" commit added about 628 lines: `RequestAssist.kt`, `RequestAssistTest.kt`, `CreateRequestScreen.kt`, `Router.kt`)

## Time

Approx. ___ minutes

Start time: ____________ ; End time: ____________

## Result / reflection

The request screen now starts as a chat. It finds loose, typo-tolerant matches, opens the listing on a tap, and falls back to a prefilled form. It runs on the device with no API key or server route. Planning was the part that mattered most: my second review caught problems the first plan would have shipped (false matches, my own listings, wrong course codes), and fixing them in the plan was cheaper than fixing them in code. The approach was effective, but the matching is rule-based, so unusual wording will not be understood.
