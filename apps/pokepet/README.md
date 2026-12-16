# PokéPet

A floating Pokémon (Pikachu by default; Mewtwo, Arceus, the legendary trios, any Pokédex number) that reacts when
Claude finishes or needs you, like the Codex pet, on Android. Root optional but recommended.

| Where Claude runs | How the pet hears it |
|---|---|
| Claude Code in Termux | hooks: `Stop` (reply text), `Notification`, `UserPromptSubmit` (working dot), `PermissionRequest` (Yes / No) |
| Claude app chats, Code sessions (remote / cloud), scheduled tasks, research | notification listener (`com.anthropic.claude` channels completion, bogosort, routines, compass, dispatch) |
| Claude Duet | notification listener (`com.anthropic.aibo`) |

What it does
- Drag anywhere; release and it snaps to the nearest edge. Swipe it toward an edge (or drag it past) and it tucks away, peeking.
  Tap a tucked pet to bring it out. Long-press = settings. "Call pet" launcher icon and the Quick Settings tile bring it back.
- Reply: the pet peeks out, plays its animation, a thunderbolt bursts around it, a bubble shows the first lines, and a
  Live Update chip shows the first letters in the status bar (Samsung: Developer options > Live notifications for all apps).
  Tap the pet or bubble to open the reply in its app.
- Needs permission (Claude Code): when you are not looking at Termux/Claude, a pop-up and the bubble show **Yes / No**
  (and "In terminal"). Open Termux or Claude and the question moves back to the normal dialog. Times out after ~10 min.
- Bolt colour = today's charge: yellow, gold (5 replies), orange (20), electric blue (50); red for questions. The pet
  dims after 30 quiet minutes. Settings shows today's count and reply history.
- Quiet while Termux / Claude is already in front (just a hop). Hidden in landscape. TalkBack actions: open, Yes, No, tuck, settings.

Battery: no foreground service, no timers. The notification listener keeps the process alive; the sprite animates only
while reacting (~3.6 s). Measured idle: 1-3 CPU ticks per minute. Hook cost: ~0.1 s per event (`su -c am`; Termux's own
`am` takes 6 s and is only the fallback).

Build: `bash build.sh` (Termux: javac, d8, aapt, apksigner). Sprites come from [PokeAPI/sprites](https://github.com/PokeAPI/sprites)
(Showdown GIFs, HOME renders as fallback) at build time and are not committed; Pokémon art © Nintendo / Game Freak / The Pokémon Company.
Personal fan project, not affiliated.

Hooks: `pokepet-hook install` / `uninstall` (edits `~/.claude/settings.json`, backup in `settings.json.pokepet.bak`),
`pokepet-hook test "text"`.
