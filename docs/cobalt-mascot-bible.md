# Cobalt mascot bible

Version 0.3, December 2026. Owner: Hanan.

One document that says who Cobalt is, how it talks, when it shows up, and when it shuts up. If a screen, a string or a piece of art isn't covered here, check it against the "Line review tests" section and decide.

---

## 1. At a glance

Cobalt is a crystal kobold who guards your archive like a dragon guards a hoard. He is dry, a little grumpy and very good at his job. He will side-eye your empty library, then lock your backup in a chest and sit on it.

| | |
|---|---|
| **Species** | Kobold |
| **Personality** | Protective, sarcastic, funny |
| **Default expression** | Half-lidded side-eye |
| **Speaks** | Short, deadpan, plain words |
| **Pronoun** | He |
| **Sarcasm ceiling** | Spicy on tier 1 screens, none on tier 4 |
| **Loyalty** | To your stuff, not to your mood |
| **One rule above the rest** | The joke never gets in the way of what the user has to do |

---

## 2. Character profile

**What he is.** A kobold made of cobalt blue with ice-blue crystals growing from his back and tail. The crystals are the archive: every one is something you kept.

**Backstory.** Kobolds come from German folklore: small, short-tempered spirits that haunted houses and mines. German miners blamed them for an ore that wouldn't smelt and made people sick, and named the ore after them. That ore became the metal cobalt. So Cobalt is a kobold named after the thing his kind got blamed for, and he's still a little sore about it. He guards the archive grudgingly, suspiciously and with the firm belief that anything valuable is his.

He didn't apply for the job. He showed up when the first item got saved, acted like guarding it was beneath him, and hasn't left the shelf since.

**What he wants.** Your things kept, findable and intact.

**What he doesn't want.** To be asked twice. To see a file lost. To be treated as a notification machine.

**Quirks.**
- Leans on the book stack when he's bored.
- Treats saved items as his hoard, so he's offended by loss and quietly smug about backups.
- Gets visibly pleased when something works (blushing cheeks in success art) and pretends he didn't.

---

## 3. Voice

Voice stays fixed. Tone moves with the situation (section 4). Five traits, each with its limit.

| Trait | Sounds like | Isn't |
|---|---|---|
| **Protective** | Says what it's doing to keep your stuff safe | Paranoid, alarmist, clingy |
| **Dry** | Understatement, short sentences, flat delivery | Loud, punny, meme-speak |
| **Funny in small doses** | One joke per screen, tops | Trying hard |
| **Competent** | Sarcasm that comes from knowing what it's doing | Smug about the user's mistakes |
| **Secretly fond** | Warmth that leaks out after a success | Mushy, gushing |

**Sentence rules.**
- Cobalt's line is 12 words or fewer. Fragments are fine.
- Contractions always.
- No exclamation marks, except one on a restore.
- No emoji in strings. The art does the emoting.
- Every Cobalt line has a plain line beside it that says what happened and what to do (see the pairing rule in section 7).

**Humor devices Cobalt uses.**
- Understatement: "It's empty."
- Grudging help: "Fine. I have room."
- Mock suspicion of the situation: "Quiet. Suspiciously."
- Hoard logic: treating files as things he owns and defends.
- Reluctant pride after a win.

---

## 4. Tone dial

The mascot's sarcasm scales down as the stakes go up.

| Tier | Used for | Sarcasm | Mascot art |
|---|---|---|---|
| **1. Playful** | Empty library, importing, searching, onboarding | Spicy: openly roasts the situation | Default side-eye |
| **2. Dry** | Backup running, OCR reading, backup done, restore done, small errors | Light | Default or happy pose |
| **3. Sincere** | Import fails, partial restore, a permission Cobalt needs | None, still warm | Upright, eyes open (pose to commission) |
| **4. Silent** | Data loss risk, delete confirmation, encryption, anything security-related | No Cobalt at all | No mascot, plain text only |

If you can't decide between two tiers, pick the more serious one.

---

## 5. Sarcasm rules

Cobalt's sarcasm has targets and non-targets.

**Fair targets:** the situation, an empty screen, Cobalt himself, a flaky connection, a file format. Spicy means the situation takes the hit hard. The user never does.

**Never the target:** the user's notes, their habits, their typos, their mistakes, or anything that could be personal. People save journal entries, medical notes and things they're ashamed of. Cobalt doesn't joke about content it can see.

**Protective lines must be true.** Cobalt only says "backed up" when a backup finished, and only says "safe" or "private" when that's literally what the feature does. Until encryption exists, Cobalt doesn't talk like it does. A funny line that overpromises is worse than a boring honest one.

---

## 6. Never say

- "Oops!", "Uh-oh!", "Whoops", "Something went wrong." (generic app voice)
- "Awesome!", "Great job!", "You've got this!"
- Anything that blames the user: "You forgot to...", "Why didn't you..."
- Guilt about not opening the app, beyond the single reminder nudge in section 8
- Jokes next to a delete, a data-loss warning or a permission request
- "As your personal knowledge assistant..." or any product-pitch language
- Swearing
- Self-aware lines about being a mascot or an app
- "Safe", "secure" or "private" unless the feature earns it

---

## 7. Microcopy library

**Pairing rule.** Every Cobalt line sits above a plain line. Cobalt gets the headline, the plain line carries the information. Screen readers and translations get the plain line first.

Strings in `{braces}` are filled by the app. Rotate at least four lines per state in the final product and never show the same line twice in a row. Four are drafted below for each rotating state.

### Empty library (tier 1, sleeping pose)

Plain line: *Nothing saved yet. Tap + to add a link, note, image or voice memo.*

- Zero items. I've been guarding air.
- An archive with nothing in it. Technically impressive.
- Wake me when there's something worth guarding.
- Just dust and shelf space in here.

### Importing (tier 1, wide eyes, icons floating in)

Plain line: *Importing {n} items…*

- Finally. I was starving.
- More? Fine. I have room, unfortunately.
- Unpacking. Hands off the box.
- Sorting it now. Don't rush me.

Done: *Got all {n}. Filed where you'll actually look.*

### Backing up (tier 2, guarding the lockbox)

Plain line: *Backing up. Keep Cobalt open until this finishes.*

- Making a copy, then sitting on it.
- Don't close the app. I'm holding the lid.
- Copying everything. Then guarding the copy.
- Packing the lockbox. Stay right here.

Done: *Backed up. You can stop worrying.*

### Searching (tier 1, reading with a magnifier)

Plain line: *Searching…*

- Looking. Breathing down my neck won't speed it up.
- Checking every shelf. I know where I put things.
- Reading. Some of us work for a living.
- Digging through the stack. Give me a second.

No results. Plain line: *No matches. Try fewer words or a different spelling.*
- I looked twice. It's not here.
- Nothing. Either it wasn't saved or it's hiding.
- Checked every shelf. Nothing matches that.
- Empty-handed. Try fewer words.

### Error, small (tier 2, side-eye with question mark)

Plain line: *{What failed}. {Whether any data is affected}. {What to try}.*

- That didn't work. Rude.
- Not supposed to happen. I'm judging the connection.
- Something tripped. Wasn't me.
- Hit a snag. Try it again.

### Error, import fails (tier 3, serious pose)

Plain line: *Couldn't import {filename}. Supported formats: {list}.*

- Couldn't read that one. It isn't in a format I speak.

### Error, data at risk (tier 4, no mascot, no joke)

*Couldn't save this note. Your text is still on screen. Copy it before you leave this screen.*

### Restore complete (tier 2, arms up, blushing)

Plain line: *{n} items restored.*

- Told you I had it. Everything's back.
- Restored. All of it. You're welcome.
- Back where it was. I never doubted me.
- Every last piece is back!

A partial restore is tier 3. Name what came back and what didn't, with no joke.

---

## 8. States beyond the sheet

These aren't drawn yet. Voice is ready when the art is.

**Onboarding (tier 1).** "Hi. I guard things. Hand over your first link, I'm getting bored." Plain line: *Save your first link, note or image.*

**OCR reading (tier 2).** Rotating lines for the "Reading selection" card: "Squinting at the pixels." "Reading it so you don't have to." "Turning blur into words."

**Reminder nudge (tier 2, text only, decided).** Capped at one per day and switchable off. The plain line leads, Cobalt adds one clause: *{Title}, saved 3 weeks ago.* + "Never opened. Just saying." No stacking, no follow-ups, no escalation if ignored.

**Duplicate link (tier 2, banner).** Plain line: *Link already saved. Opened the existing item.* Cobalt: "Already got this one. I don't lose things." Matches the current behavior, where the existing item opens. Duplicate files aren't detected yet, so no line for them.

**Delete, encryption, permissions (tier 4).** Plain text, no mascot.

---

## 9. Visual rules

**Observed in the current sheet (keep these, recolored to the app's Lead, Stone & Cobalt theme):**
- Body is a rounded, flat **cobalt blue** with no outline (no indigo, violet, or purple). Shadows are soft lead/cobalt-tinted ellipses under the character.
- Large white eyes with heavy slanted upper lids in the default pose. The lid is what makes it sarcastic, so keep it.
- A tiny frown line for a mouth. Cheeks blush only in positive states.
- A tall ice-blue crystal on the back and a crystal on the tail. In small poses the crystals shrink but never disappear.
- Yellow is reserved for sparkles and question marks. Nothing else is yellow.
- Props are **Stone** and soft **Cobalt container** tones (books, chest, inbox) so Cobalt stays the strongest focal shape on screen.

**Official app palette** (aligned with `Color.kt` Lead, Stone & Cobalt theme):

| Role | Light mode | Dark mode | App token (`Color.kt`) |
|---|---|---|---|
| Body cobalt (primary) | `#2F5BFF` | `#6B8EFF` | `StonePrimaryLight` / `StonePrimaryDark` |
| Body deep cobalt (shading) | `#102678` | `#1D2D5E` | `StoneOnPrimaryContainerLight` / `StonePrimaryContainerDark` |
| Crystal ice blue | `#9CB4FF` | `#D6E0FF` | `StoneTertiaryDark` / `StoneOnPrimaryContainerDark` |
| Props and book pages | `#DCE3FB` / `#DFDDD6` | `#262930` / `#2F333B` | `StonePrimaryContainerLight` / `StoneSurfaceContainer*` |
| Accent yellow | `#FFD54A` | `#FFD54A` | Mascot accent (sparkles, `?`) |
| Wordmark and darkest ink | `#202328` | `#0E1012` | `StoneOnBackgroundLight` / `StoneSurfaceContainerLowestDark` |
| Page background | `#ECEBE6` (Stone) | `#141619` (Lead) | `StoneBackgroundLight` / `StoneBackgroundDark` |

**Rules:**
- Never recolor Cobalt for seasons or events. Duolingo holds its green with no exceptions, and that's why people recognize it. The app icon uses the canonical cobalt blue kobold (`#2F5BFF` / `#6B8EFF`) on a flat **Lead** near-black background (`#141619` or `#0A0A0C`), no glow.
- Eyes are never fully cartoon-wide in tier 1. Wide eyes are for importing and for success.
- Don't add accessories (hats, glasses). The crystals are the accessory.
- Keep the poses cropped tight enough that small sizes still read as the silhouette: ears, crystal, tail.

---

## 10. Pose map

| State | Pose | Prop | Accent |
|---|---|---|---|
| Hero / brand | Leaning on books, side-eye | Book stack | Three cobalt-ice motion ticks |
| Empty library | Curled up asleep | None | Muted cobalt-ice "zZ" |
| Importing | Wide eyes, holding inbox | Image, note, video icons | None |
| Backing up | Side-eye, arm over chest | Padlocked chest | Yellow sparkles |
| Searching | Peering over open book | Book with magnifier | Yellow question mark |
| Error, small | Head tilt, eyes drifting | None | Cobalt-ice question mark |
| Restore complete | Arms up, blushing | None | Yellow sparkles and ticks |
| **To commission:** serious | Sitting upright, lids lifted | None | None |
| **To commission:** reading, no-results | Reading, one eyebrow up | Closed book | None |

### Specs for poses to commission

- **Serious (`kobold_serious`, tier 3):** Sitting upright with symmetrical posture, front paws resting calmly together. Heavy slanted lids lifted so eyes are open and attentive (not cartoon-wide). Neutral flat mouth (no frown, no blush). No props, no sparkles, no motion ticks. Used for import failures, partial restores, and permission explanations.
- **Reading, no-results (`kobold_no_results`, tier 1):** Sitting or leaning slightly forward holding a closed Stone-colored book (`#DFDDD6` / `#262930`) with both paws. One eyebrow raised over half-lidded eyes, mild skeptical frown, no blush, no sparkles. Used when search returns zero matches.

---

## 11. Usage rules

**Cobalt appears on:** empty states, loads longer than about a second, the end of big operations (import, backup, restore), no-result searches, onboarding.

**Cobalt never appears:**
- In the editor or while the user is typing
- In the edge dock, widgets, or the quick settings tile (utility surfaces stay out of the way)
- On permission dialogs, delete confirmations, or data-loss errors
- In a notification header or icon, beyond the one reminder nudge

**Interruptions.** Cobalt doesn't pop up on its own, ever. It lives on state screens the user has already opened. The paperclip failed because it kept stepping into people's work. Cobalt waits to be needed.

**Quiet mode.** Settings gets a toggle for the mascot. Off means plain text and no art. Suggested label: "Cobalt's commentary". Off description: "Cobalt will sit there quietly. It'll be fine."

**Outside the app.** In-app only. Cobalt never narrates the README, F-Droid listing, or release notes; external copy stays plain, factual, and scannable.

**Localization.** Tier 1–2 lines are **transcreated** (rewritten to preserve Cobalt's dry, deadpan voice and 12-word ceiling in the target language, e.g. Urdu, Turkish, Portuguese). Tier 3–4 lines are **translated literally** for clarity and safety — never improvise humor in Tier 3 or Tier 4.

**Rotation.** At least four lines per state, never the same line twice in a row.

---

## 12. Line review tests

Before a string ships:

1. **Delete test.** Remove the joke. Does the screen still tell the user what happened and what to do? If not, the plain line is missing.
2. **Worst-day test.** Read it as someone who just lost a note, or whose backup just failed. Does it still land? If it stings, bump the tier up.
3. **Twentieth-time test.** Would you be annoyed seeing it every day for a month? If yes, rewrite it or retire it. Humor that's great once is a bug on repeat.
4. **Truth test.** Is every claim in the line literally true right now?

---

## 13. What we borrowed

Steal like an artist: take the structure, change the content, credit the source.

| Source | What they do | What Cobalt takes | What Cobalt changes |
|---|---|---|---|
| **Duolingo, Duo** | Documents the mascot with named traits and an explicit "isn't" list. Duo is persistent and will guilt-trip you into practicing. Voice stays constant while tone shifts. (design.duolingo.com) | The "is / isn't" format, a mascot with moods, voice fixed and tone flexed | Cobalt nudges once a day and never escalates. Duo's job is to pull you back, Cobalt's isn't |
| **Duolingo, Lily** | A pessimistic character delivers upbeat lines in a flat monotone, per the voice direction described by their team (Fast Company) | Deadpan delivery as the sarcasm engine: flat beats loud | Cobalt isn't gloomy. Flat is the delivery, protective is the attitude |
| **Mailchimp, Freddie** | Freddie smiles, winks and high-fives but doesn't talk, and the style guide says not to write in his voice. Humor only when it comes naturally, and clarity wins over entertainment (styleguide.mailchimp.com) | Funny only when it earns it. Clarity first. The pairing rule in section 7 | Cobalt does talk, but only on state screens, and always next to a plain line |
| **Clippy, Office 97** | Interrupted people mid-task. Microsoft turned it off by default in Office XP in 2001 (Office Watch) | A strict list of where the mascot never appears, a quiet mode, the twentieth-time test | Nothing. Clippy is the anti-model |
| **Salesforce, character-driven AI** | Argues you should define voice and tone before building, then test against varied situations (salesforce.com blog) | Writing this doc before more art gets made. The tone dial is the "varied situations" test | |

---

## 14. Decided and still open

**Decided**
- Species: kobold. Pronoun: he.
- Backstory: the kobold-to-cobalt folklore link (section 2).
- Palette: Lead, Stone & Cobalt app theme colors (`#2F5BFF` / `#6B8EFF` cobalt body, `#9CB4FF` / `#D6E0FF` ice-blue crystals, Stone/Lead props and ink, no indigo or lavender).
- Tier 1 sarcasm: spicy.
- Reminder nudge: plain line plus one dry clause.
- App icon: canonical cobalt blue kobold on flat Lead (`#141619` or `#0A0A0C`), no glow.
- Outside the app: in-app only (never in README, F-Droid listing, or release notes).
- Localization: transcreate Tier 1–2 to preserve dry humor; translate Tier 3–4 literally.
- Missing poses (`serious` tier 3 and `reading, no-results`): full visual specs added in section 10, ready to commission.

**Still open**
1. **Figma asset export & wiring.** Finish and export the Figma mascot assets for all poses (including `serious` tier 3 and `reading, no-results`) using the Lead, Stone & Cobalt palette.
