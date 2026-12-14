### Chris's AI Usage for Milestone 4b:

**Title:** AI assistance for the chat feature (conversation and message storage, live WebSocket messaging, tests) plus merge conflict resolution

**Status:** Accepted

**Decided by:** Chris (individual).

**Context:**
JACpot's Chat screens only showed sample data. For Milestone 3 messaging, two verified students needed to open a conversation from a listing or a request, see the full message history from Supabase in time order, and receive new text messages live without refreshing. Only the two participants could be allowed to read, send or receive in that conversation. This touched the Ktor server, Supabase, the shared API client and the Chat screens, and it had to work on every platform we ship (desktop, web and Android). Later, merging `main` into the chat branch caused conflicts in the listing and request detail dialogs.

**Decision (AI Prompts & Outputs):**
I used Cursor as my main tool for this work [grok 4.7]. I used its Plan mode to design each feature, and its Ask/chat mode to get the code in numbered steps with absolute file paths so I can verify and look over everything. For the WebSocket work I then pasted steps in the repository, and asked cursor to run the Gradle tests and start the server and apps for me in the terminal. I reviewed the plans, the results and the test output myself.

- **Prompt 1 (conversation storage plan):** Asked for a plan to implement conversation and message storage and endpoints, with the acceptance criteria (two students per conversation, listing owner is the seller, no duplicate conversations, non-blank messages, no access for a third student or an anonymous caller, no conversations from sold, deleted, closed, fulfilled or expired items).
  - **Output:** A server-only plan that follows the existing request pattern. `POST /conversations` takes exactly one of `listingId` or `requestId` and assigns the roles. It added a new SQL file for the `conversations` and `messages` tables (partial unique indexes so a repeat returns the same conversation, row level security, `service_role` grants only), new `StudentStore` methods, a `ConversationRoutes.kt` file, API client methods and a route test plan. The Chat screens stayed untouched.
- **Prompt 2 (code for the storage plan):** Asked for the code in steps in chat mode, with absolute paths.
  - **Output:** Eight steps to paste: `003_conversations.sql`, the `NewConversation` and `NewMessage` bodies, the store interface and an `OpenedConversation` type, the in-memory store (with a test-only way to mark a listing sold or deleted), the `SupabaseGateway` methods, `ConversationRoutes.kt`, the `JacpotApi` methods and `ConversationRouteTest.kt`, plus the command to run the test.
- **Prompt 3 (live messaging plan):** Asked for a plan for Ktor WebSocket messaging so messages appear live for both students, with history loaded from Supabase when a conversation opens.
  - **Output:** The "Live chat websockets" plan. Sending stays on the existing `POST /conversations/{id}/messages`, which stores the message and then pushes the stored row to every open socket. A `ConversationHub` keeps sockets per conversation. The socket route is `/conversations/{id}/live?token=` and sits outside bearer auth, because browser and Wasm clients cannot set an `Authorization` header. A missing token, an unknown conversation or a third student is closed before joining the hub. Starting a conversation from a listing or request was left out of scope.
- **Prompt 4:** Asked for the code in steps in chat mode, with absolute paths.
  - **Output:** Code only, nothing applied, covering dependencies, the hub, the live route, the client API, the view model and the Chat screens.
- **Prompt 5:** "Do steps 1 through 7."
  - **Output:** The agent applied the edits waiting on my approval each step of the way so I could understand and follow along with the WebSocket even though it was the first time developing this for me (Ktor WebSocket dependencies, `ConversationHub.kt`, the live route, `JacpotApi` and `ChatViewModel` changes, the `Router` and `ChatScreen` wiring, `MergeMessageTest`) and ran the tests. The first run failed because a closed socket's exception was no longer a cancellation, so the hub's check never matched. It fixed that by dropping a failed socket directly, and the tests passed.
- **Prompt 6:** "Add the step 8 tests."
  - **Output:** Live-delivery tests in `ConversationRouteTest`. Two participants receive stored messages in order, a blank message returns 400 and is not pushed, and a third student, a missing token and a missing conversation are closed. The first run needed the WebSocket `close` extension and a numeric close code comparison, then passed.
- **Prompt 7 (testing it for real):** Asked how to test the real functionality, then asked it to start the server, the desktop app and the web app. Later asked it to create one real listing and one conversation in PowerShell.
  - **Output:** A test plan using two separate clients (desktop and browser, since two desktop windows share one login). The agent started the API on port 8080, the desktop app and the web app on port 8081. Only one student account existed, so it created a second student and a listing through the API, then opened a conversation between them.
- **Prompt 8:** Asked whether a listing posted on desktop should show up on web.
  - **Output:** No. At that point the Marketplace listings were still kept in memory on each client and the sell form did not call `POST /listings`. Chat was the only shared part.
- **Prompt 9 (web bug):** Reported that after one message the web version says "Could not reach JACpot", and later live messages never arrive.
  - **Output:** The cause was the Wasm build. `liveMessages` used `frame.readText()`, which throws on Wasm because of its charset decoder, while the desktop CIO engine was fine. After I said "Apply the change", it switched to `decodeToString()` and made the thread reload history and reconnect if the socket drops, without showing the error. It restarted the web app with the fix.
- **Prompt 10 (test coverage):** Asked whether the tests cover the whole functionality, then asked for tests for the untested portion.
  - **Output:** A list of gaps: `ChatViewModel`, `liveMessages`, the Wasm client, the Chat screen and Supabase were all untested. It then added `ChatViewModelTest` (sorted history, live frame appended, duplicate ignored, send, blank draft ignored, reconnect after a dropped socket, history load error) and a route test that drives `JacpotApi` against the real server routes. Both passed.
- **Prompt 11:** Asked how to run all of the app's tests, then pasted a build error.
  - **Output:** `.\gradlew.bat :server:test :shared:allTests`. The error was not a code problem: Gradle could not find an Android SDK for `:shared:testAndroidHostTest`. It gave a command that skips the Android host tests.
- **Prompt 12:** Asked for a PR description for the whole chat feature, from the "Chat screen with mock data implemented" commit onward, in the format of a good example PR.
  - **Output:** A PR description grouped into chat screens, conversation and message storage, live delivery, client messaging and testing. It read the commit list first so the text matched what landed.
- **Prompt 13:** Asked whether the chat feature works with real requests.
  - **Output:** The server accepts `POST /conversations` with a `requestId` and applies the buyer and seller roles and the closed or expired checks. The app, however, has nothing in the request UI that starts that conversation yet, and the thread header only shows the request title once the request list has loaded.
- **Prompt 14 (merge conflicts):** Got conflicts merging `main` into the chat branch in `ListingDetailsDialog.kt` and `RequestDetailsDialog.kt`, and asked it to find the cause and decide only with my approval.
  - **Output:** Both sides had added the Message seller / Contact buttons. The only real difference was a `canMessage` flag that exists only on my branch, which `ChatScreen` sets to false so the contact button is hidden when you are already in that chat. It asked me to choose, and I approved keeping my branch's versions of both files. It then merged `main`, kept those two files, reviewed what the merge brought in and tried to commit. The session ended before the output shows the commit finishing, so I confirmed the merge result myself.

**Key decisions:**

- _(Chris)_ Keep `POST /conversations/{id}/messages` as the only write path. The socket only pushes a message after it has been stored, so history, validation and storage did not change.
- _(Chris)_ Enforce access in Ktor with the service role, the same way requests already work, and keep the conversation SQL in its own numbered file in `server/sql`.
- _(Chris)_ Put the live socket outside bearer auth and pass the session token as a query parameter, because browser and Wasm clients cannot set an `Authorization` header. The server still checks the token and the participants before the socket joins the hub.
- _(Chris)_ Merge the sender's POST response and the socket echo by message id, so the sender sees one copy.
- _(Chris)_ Decode socket frames with `decodeToString()` and reload history and reconnect when the socket drops, so the web build keeps working.
- _(Chris)_ Keep `canMessage` in the dialogs when merging `main`, so the contact button stays hidden inside a chat.
- _(Chris)_ Starting a conversation from a listing or request screen, and sorting the chat list by latest message, were left for separate tasks.

**Rationale [MANUAL INPUT REQUIRED]:**
As for my rationale, with Ktor Websocket being an integral part of the chatting feature for our jacpot app I had no choice but to use AI for this to go over development smoothly. It had been the first time I had been exposed to websocket code so I had to plan out the implementation and made sure I always understood what was happening and thus I had to use AI to generate code for this and be able to follow every step as I instructed. I also used it for conversation storage and endpoints which I am mostly familiar with so it was not a hassle to understand and be able to know what was done well and what wasnt. Other than these big implementations I used it to make life easier for merge conflicts which meant less time was wasted for that part of development.

**Consequences / AI Generation Limits:**

- **AI-Generated Code:** _35%_ Cursor wrote the conversation storage and endpoints, the WebSocket hub and live route, the client API and view model changes, and the tests. That part I did was:
  - writing the acceptance criteria and reviewing each plan before any code was written
  - pasting the Ask mode code, and approving the agent's edits for steps 1 through 7
  - running the SQL in Supabase and starting the server and apps
  - testing with two different students on desktop and web, which is how the web bug was found
  - deciding how to resolve the merge conflicts
  - asking for the missing tests and the PR description
  - The chat screen layout and validation logic itself

  The Chat Buy Request Widget and the UI/UX work were done as my AI level up. They are not part of this 35% and are reported separately, since AI level ups are excluded from the 50% limit.

- **Mistakes during the session:**
  - The first hub version treated a closed socket's exception as a cancellation, so failed sockets were not dropped. The first test run caught it.
  - The first step 8 tests used the wrong WebSocket close handling. The second test run caught it.
  - Frames were decoded with `readText()`, which throws on Wasm. After the first live message the web app showed "Could not reach JACpot" and missed later messages. The tests did not catch this, I found it by testing with two students. It was fixed afterward.
  - The first tests did not cover the client at all. I noticed the gap and asked for the missing view model and client tests.

- **Impact:** Two logged-in students can open a conversation, load its full history in time order, and receive new text messages live on desktop and web. Only the buyer and the seller can read, send or receive in that conversation. The chat branch was brought up to date with `main` without losing the `canMessage` behavior.
- **Chat Transcript:** Cursor runs locally, so there is no share link. The repository contains all the prompts and responses in a pdf.
