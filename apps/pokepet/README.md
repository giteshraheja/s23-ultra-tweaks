# PokéPet

A floating Pokémon (Pikachu by default; Mewtwo, Arceus, the legendary trios, any Pokédex number) that reacts when
Claude finishes or needs you, like the Codex pet, on Android. Root optional but recommended.

| Where Claude runs | How the pet hears it |
|---|---|
| Claude Code in Termux | hooks: `Stop` (reply text), `Notification`, `UserPromptSubmit` (working dot), `PermissionRequest` (Yes / No) |
| Claude app chats, Code sessions (remote / cloud), scheduled tasks, research | notification listener (`com.anthropic.claude` channels completion, bogosort, routines, compass, dispatch) |
| Claude Duet | notification listener (`com.anthropic.aibo`) |

What it does
- Drag anywhere; it snaps to the nearest edge. Swipe toward an edge to tuck it away (peeking); drag it down onto the ✕ to hide it.
  One launcher icon: opens settings; long-press it for "Call pet". The Quick Settings tile also calls / tucks the pet.
- Reply: the pet peeks out, animates, a thunderbolt bursts around it and a speech bubble (light/dark, type-coloured accent,
  tail pointing at the pet) shows the first lines. A Live Update chip shows the first letters in the status bar.
  Tap the pet = open the Claude app (then Duet, then Termux) for the newest reply; double-tap = the whole last reply;
  hold = settings. Tap the bubble = the whole reply (markdown, Copy, Reply).
- Several sessions: the pet shows a number; tap for the list. Working: a running timer chip ("Claude Code · htm is working",
  with plan usage). Bursts from the same session within 2 minutes stay gentle (bubble only, no bolt/buzz/sound).
- Smart filter (default on): loud only for Claude Code runs of 1 min or more ("done in 4m 12s"), questions and errors;
  shorter replies just update the badge. Threshold in settings.
- Claude asks you something (AskUserQuestion, one single-choice question): the options are buttons on the pet, the
  pop-up and the reply sheet; your tap is the answer. Several questions or multi-select stay in the terminal.
- Needs permission (Claude Code, when you are not in Termux/Claude): pop-up Yes · No · Reply, bubble Yes · Always · No.
  Reply = "No, do this instead" passed to Claude. Opening Termux/Claude hands the question back to the terminal.
- Typed replies: Claude app / Duet use their own inline reply; Claude Code replies are copied and the Claude app opens (paste).
- Errors / usage limit: the pet faints (grey, lying down) until the next prompt.
- While Claude works: the timer chip's notification shows the current step ("Editing Overlay.java", "Running: tests"),
  refreshed at most every 10 s by a PreToolUse hook. On done: a change summary ("✎ 3 files · +120 −40", from
  Claude Code's own line counts). Context window: one warning per session at 85 % ("consider /compact").
- Plan usage per Claude account from the Claude Code status line (5-hour and weekly bars in settings, one card per account).
  The bolt colour follows the 5-hour usage (yellow < 50 %, orange < 80 %, red < 95 %, purple); warnings at 80 % and 95 %,
  and a burn-rate forecast ("at this pace full ≈14:20") with the reset countdown.
- Attention ladder: badge → peek + bubble → pop-up + double buzz → question unanswered 2 min: the pet steps to the
  middle, pulses, pop-up again → 10 min (opt-in): its cry even on vibrate, never in Do Not Disturb. Distinct buzzes
  (tick done, double question, long error, triple limit). Quiet in busy calendar meetings; screen off = no animations,
  one "while you were away" summary on unlock. Pop-up actions also show on a Galaxy Watch.
- Session team: each Claude Code project gets its own Pokémon (first one = your pet, then Charizard, Mewtwo, …).
- Voice on headphones: replies read aloud; questions answered by voice ("yes", "no", "always", an option number).
- Home screen widget "Claude sessions": working (live timer, current step), waiting, plan usage + context.
- StatusBar Mods 3.79+: gesture action "Last Claude reply" opens the newest reply (LastReply activity).
- Quiet hours (pet naps, no bubble/sound/chip; questions still show), evolution every 100 replies (Pichu → Pikachu → Raichu,
  Cosmog → … → Solgaleo), optional Pokémon cry (ringer on only), TalkBack actions (read, open, Yes/Always/No, tuck, settings).

Battery: no foreground service, no timers. The status line hook uses bash builtins only (~37 ms per refresh) and
broadcasts only when the numbers change. The notification listener keeps the process alive; the sprite animates only
while reacting (~3.6 s). Measured idle: 1-3 CPU ticks per minute. Hook cost: ~0.1 s per event (`su -c am`; Termux's own
`am` takes 6 s and is only the fallback).

Build: `bash build.sh` (Termux: javac, d8, aapt, apksigner). Sprites come from [PokeAPI/sprites](https://github.com/PokeAPI/sprites)
(Showdown GIFs, HOME renders as fallback) at build time and are not committed; Pokémon art © Nintendo / Game Freak / The Pokémon Company.
Personal fan project, not affiliated.

Hooks: `pokepet-hook install` / `uninstall` (Stop, StopFailure, Notification, UserPromptSubmit, PermissionRequest, PreToolUse and,
if you have none, the statusLine; edits `~/.claude/settings.json`, backup in `settings.json.pokepet.bak`),
`pokepet-hook test "text"`.
