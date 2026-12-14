# JACpot Tester Report: Testing v3

Source: "Tester form! (Responses)", rows under the `TESTTING v3` marker (Dec 13–14, 2026).
**5 testers**, all installed and opened the app without problems.

## Summary

| Metric | v3 |
|---|---|
| Overall rating (1–5) | **4.6** (4, 4, 5, 5, 5) |
| Would use at JAC | 5 / 5 yes |
| Install/open OK | 5 / 5 |
| Found what they were looking for (search) | 5 / 5 |
| Request suggestions helpfulness | 4.6 |
| Likes "the little guy" | 4 yes, 1 "it's not there" (web) |

Ease ratings (1–5), by form section:

| Section | Avg | Notes |
|---|---|---|
| Account creation | **4.4** | Lowest. 3 of 5 asked for confirm-password / show-password |
| Browse and filter marketplace | 5.0 | |
| Post an item | 5.0 | |
| Post a request | 5.0 | |
| Navigation | 5.0 | |
| Chat | 4.8 | Slow send and wobble on LG Velvet |
| Location picker | 5.0 | |
| Profile | 4.8 | Header avatar does not open profile (2 testers) |

Section labels are inferred from the testers' comments. The form's headers are generic ("How easy was this to do N").

## Testers

| # | Device | Comfort with marketplaces | Rating |
|---|---|---|---|
| 1 | LG Velvet, Android 10/11 | very | 4 |
| 2 | Chrome on Windows 11 (web) | somewhat | 4 |
| 3 | Android 17 | somewhat | 5 |
| 4 | API 37.2 emulator | very | 5 |
| 5 | Pixel 9, Android 17 | very | 5 |

## Issues found

| Priority | Issue | Reported by |
|---|---|---|
| High | Account creation has no confirm-password field or show/hide password toggle (easy to mistype) | #1 |
| Med | Profile is only reachable from the nav. Tapping the name/avatar at top right does nothing | #1, #3 |
| Med | Chat sends feel slow, and the message "wobbles" into place after a delay | #1, #2 |
| Med | Account creation should sign you in directly | #2 |
| Low | Slow first load, with no loading animation (content pops in) | #4 |
| Low | Profile picture upload takes a few seconds (under 10 s) | #3 |
| Low | Listing images are cropped to a standard size, with no way to see the full image | #3 |
| Low | "Smart assist" label on requests has odd styling | #2 |
| Low | Web layout is not compact. Screen space is wasted compared to Facebook Marketplace | #2 |
| Low | The one "little guy" miss: not shown on web | #2 |

## Feature requests

- Send images in chat (#2)
- Image upload from files only, since links aren't typical (#2)
- Videos in listings (#3)
- Location picker that allows any campus location (#2)
- Filter by price (#4) and sidebar filters (#2)
- Price field that allows a `$` sign (#2)
- Option to move the navbar (#2)
- Edit existing listings (#1)

## Compared with v2

**Fixed or no longer reported**
- Chat keyboard covering about 95% of the screen (v2)
- Request date text wrapping onto two lines (v2)
- Status-bar overlap with header text (v2)
- Local photo upload (v2's top request)
- Course code not marked optional (v2)
- One v3 tester said it directly: "all the previous bugs were fixed"

**Still open**
- Confirm-password and show-password: still the most repeated ask, now 3 of 5 testers
- Chat performance feel
- No loading indicator

## Suggested next steps

1. Add confirm-password and a show/hide toggle on sign-up (small, and fixes the lowest score).
2. Make the header avatar/name open Profile.
3. Auto sign-in after account creation.
4. Add a loading state for the first load and for chat sends.
5. Triage the feature requests: chat images and price filter first.
