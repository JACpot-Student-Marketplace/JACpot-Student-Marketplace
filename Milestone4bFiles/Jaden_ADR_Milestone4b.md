### Jaden's AI Usage for Milestone 4b:

**Title:** AI assistance for uploading photos from the device (listings and profile), plus some other changes such as tester feedback changes

**Status:** Accepted

**Decided by:** Jaden (individual). Joint decisions with the team are marked _(joint)_.

**Context:**
JACpot listings could only show photos from pasted image links, which most students don't have. For my AI level up, I wanted students to upload their own photos from their device on every platform we ship (Android, web and desktop): several photos per listing, with a chosen cover photo, and later a profile photo in Luca's profile screen. This needed a file picker that works on all platforms, a place to store files in Supabase, and a new Ktor route. Chris owns the Render hosting, so server changes had to be explained to him. Testers also asked for two smaller changes: every listing must have at least one photo, and phones should show more than one listing per row.

**Decision (AI Prompts & Outputs):**
I used Claude Code (Claude desktop app, Claude Opus 5.5) as my main tool for this level up. As with my earlier work, I told it never to edit the repository: it read the code and gave me code in chat, which I pasted, ran and tested myself. Gemini was used for tests and parts of the AI usage documents.

- **Prompt 1 (main prompt):** Described the feature (upload images from the device on all platforms, several images per listing, choose the thumbnail, connect it to Luca's profile screen later), asked for code that matches our style (small files, reused components), and asked how it would work with Supabase and Ktor before any code was written.
  - **Output:** A plan instead of code. Each photo uploads as soon as it's picked, so the listing endpoints and `listing_photos` table don't change. It proposed a public Supabase Storage bucket, a new `POST /uploads/{folder}` route, server-side shrinking, and the FileKit picker. It finished with six questions (keep links? camera? Luca's part now or later? Supabase access? leftover files? size limit?).
- **Prompt 2 (answers):** Keep the links box. Camera later. Luca's part after his merge. I have full Supabase access. A comment is fine for leftover files. Raise the size limit.
  - **Output:** Checked which FileKit version matches our Kotlin 2.4.20 / Compose 1.12 (0.16.0, because 0.17 needs a newer Kotlin), then gave the full code:
    - SQL for the `photos` bucket
    - `UploadRoutes.kt`, plus `PhotoImages.kt` (shrinks photos to 1600px and turns phone photos upright using EXIF orientation)
    - `savePhoto` in the store and gateway
    - the shared `Photo.kt` models (10 MB limit)
    - `JacpotApi.uploadPhoto`, `PhotoUploader`, `PhotoPicker`, `PhotoPickerRow` and `ListingPhotosSection`
    - the `CreateScreen` changes and tests
    - a step-by-step Render note for Chris
- **Prompt 3:** Asked whether it needed to see anything in Supabase before I ran the SQL.
  - **Output:** Explained what to check in the Storage page. I ran the SQL myself.
- **Prompt 4:** Asked for a full review, because the Post Listing page showed two photo-link boxes.
  - **Output:** Found that I had missed deleting the old links block in `CreateScreen.kt`. It also caught a long `check()` line, a file name that didn't match its function (which ktlint rejects), a duplicate Gradle dependency line, and the SQL file missing from the repo.
- **Prompt 5:** Pasted ktlint errors, and said uploads failed with "Could not reach JACpot".
  - **Output:** The ktlint errors were caused by the AI's own `// NEW` markers placed after doc comments. For the upload error, it checked the hosted server and found the route returned 404: the Render server hadn't been redeployed with the new code. It explained how to test against a local server first.
- **Prompt 6:** Asked for the PR description in our template.
  - **Output:** PR text for #43 with LOE left for me to fill in.
- **Prompt 7:** Two merge conflicts after Luca's profile screen merged.
  - **Output:** Both conflicts came from us adding code at the same spot in `JacpotApi.kt` and `StudentStore.kt`. The fix was to keep both sides.
- **Prompt 8:** Luca's screen was merged, so I asked for the profile photo upload, plus the two tester changes (at least one photo per listing, more than one listing per row on mobile).
  - **Output:**
    - an "Upload from device" button in Luca's Change Photo dialog, which reuses the same picker and upload code with the `profiles` folder and saves immediately
    - a form-only check requiring at least one photo, so existing listings aren't affected
    - a 2-column grid on phones for Marketplace and Home
- **Prompt 9:** PR description for #47.
- **Prompt 10:** A PDF of this conversation for the AI usage log.

**Key decisions:**

- _(Jaden)_ Upload each photo when it's picked, and keep storing plain links. This meant no changes to listing endpoints, tables or cards.
- _(Jaden)_ Keep the "Photo links" box alongside uploads, since removing it later is easier than adding it back.
- _(Jaden)_ The server shrinks and re-encodes every photo as a JPEG, so storage stays small and phone photos aren't sideways.
- _(Jaden)_ Shortcuts left as comments: HEIC/WebP photos are refused, and removed or abandoned uploads stay in storage.
- _(Jaden)_ Camera capture postponed.
- _(joint)_ Replace my planned AI natural-language search level up with photo uploads.
- _(joint)_ Wait for Luca's profile screen to merge before adding profile photo upload.
- _(joint, from testers)_ Require at least one photo per listing in the app only, and show 2 listings per row on phones.

**Rationale [MANUAL INPUT REQUIRED]:**
_[Why you chose photo uploads as your level up, why you used Claude Code for it, and what you learned from reviewing its code. Write this in your own words.]_

**Consequences / AI Generation Limits:**

- **AI-Generated Code:** _15%_ Claude wrote code for the changes requested by testers along with the AI level up, that part I did was:
  - pasting it in and fixing what I missed (the duplicate links box)
  - fixing lint errors and resolving merge conflicts
  - running the SQL in Supabase
  - testing on each platform
  - deciding what to keep or change

  AI level ups are excluded from the 50% limit, so this is reported separately from the rest of my code.
  The percentage accounts for the changes made for the testers, and other code changes such as the minSDK fix and the home screen implementaiton

- **Mistakes during the session:**
  - The AI's `// NEW` markers after doc comments broke ktlint.
  - I missed deleting one old block, which caused the duplicate links box.

  Both were caught in review before merging.

- **Not verified by AI:** None of the code was compiled or run by the AI. All builds, tests and app testing were done by me.
- **Impact:** Students can now post listings with real photos from any platform, choose the cover photo, and set a profile photo. Testers' two requests were added in the same sprint.
- **Chat Transcript:** Claude Code runs locally, so there is no share link. The full conversation is in `JACpot_AI_Usage_Photo_Upload.pdf` which should be in this folder as well.
