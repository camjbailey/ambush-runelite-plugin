# Ambush — a RuneLite plugin

Aggressive mobs are invisible until they land a hit on you.

If a mob would attack you when you get close, you never see it — no model, no
health bar, no hover text, no menu entry — until the tick a hitsplat shows on
your character (even a 0), or one shows on the mob from your own attack.
Everything else is completely normal: visible, clickable, interactable.

Two Java files and a text list of mob ids. No network calls. The plugin only
changes what your own client draws and which menu entries it shows you; it
sends nothing and automates nothing.

## The rules it follows

- A mob is hidden only if the OSRS Wiki lists its type as **aggressive**
  (1,862 NPC ids in `src/main/resources/aggressive-ids.txt`).
- Aggressive mobs stop being aggressive once your combat level is **more
  than double** theirs — so past that point they stay visible as normal,
  and stay attackable. (On a 126 main, only aggressive mobs level 63+ can
  ever be hidden.)
- In the **Wilderness** that level rule doesn't apply in-game, so by
  default it doesn't apply here either: aggressive mobs stay hidden there
  at any level. A setting can turn that exemption off.
- A hidden mob appears only when a hit lands — its hitsplat on you, or
  yours on it. Not when it targets you, not when it walks up. Heal, poison
  and venom splats don't count.
- A mob fighting someone else is visible only while that fight is live —
  a damaged mob wandering off on its own is invisible again. Because a
  hidden mob has no menu entry, you can't first-strike or lure one: it has
  to hit you before a safespot fight can start.
- When a mob goes from visible to invisible — a fight ending, or you
  leaving an area — its outline flashes red for a single tick, then it's
  gone. No fade; the red tick is the only goodbye.
- After the game's **10-minute aggression tolerance**, hidden mobs
  appear again — solid, but wearing a **super-thin green outline** that
  marks them as lapsed-aggression: still the same mob, just no longer a
  threat. Tolerance uses the same model as RuneLite's NPC Aggression
  Timer: the game remembers two anchor tiles, and mobs lose interest
  within 10 tiles of either anchor once 10 minutes pass without the
  anchors moving. Leaving both areas moves the oldest anchor to your
  feet and restarts the 10 minutes. The anchor state is saved at logout
  and restored if you log back in on the same tile, so an idle logout
  doesn't cost you the timer.
- Your own follower/thrall is never hidden.

## Settings

- **Min / Max mob level** — mobs outside the range are never hidden
  (0 = no limit).
- **Wilderness exempt** — on (default): the double-level rule and the
  tolerance outline don't apply in the Wilderness. Off: same rules as
  everywhere else.
- **Hide other players' opponents** — on: a mob busy fighting someone
  else stays completely hidden until it breaks off and hits you.
  Off (default): other players' fights are visible while they're live.
- **Tolerance outline** — turn off in places where aggression never
  lapses (God Wars, boss areas), so lapsed mobs don't appear outlined
  while they're still fully aggressive in-game.
- **Show NPC-vs-NPC fights** — on: mobs fighting other NPCs (guards,
  quest fights) are visible while they fight. Off (default): only fights
  involving a player ever show.
- **Tolerance outline color / width** — the lapsed-aggression outline
  (default green, 1px), plus a **Tolerance fill** toggle that washes
  those mobs in a translucent version of the color.
- **Disappear flash color / width** — the visible-to-invisible outline
  flash (default red, 2px).
- **Show aggression area lines** — draws the borders of the two
  tolerance areas, like the NPC Aggression Timer: red while the timer
  is still running, green once mobs are tolerant. Run past a line to
  reset the timer. (Hover any setting in the panel and its description
  pops up as a tooltip — the descriptions are the tooltips.)

## Install & run (Linux Mint)

You need a JDK — **17 or 21 only**:

```bash
sudo apt update
sudo apt install openjdk-21-jdk    # openjdk-17-jdk is equally fine
java -version                      # must say 17 or 21
```

⚠️ Do **not** install `openjdk-25-jdk` or a newer "default" JDK: the build
tool (Gradle 8.10) cannot start on Java 24+. If `java -version` says 25+,
run `sudo update-alternatives --config java` and pick the 17 or 21 entry,
or prefix the run command with
`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`.

Then, from this project folder:

```bash
./gradlew run
```

That launches a developer-mode RuneLite with Ambush pre-loaded. Log in with
your own account as normal. If Ambush isn't on, enable it in the plugin list
(wrench icon → search "Ambush"). The first run downloads Gradle, the RuneLite
deps and the game files — it's slow once, then cached. There is no install
step and no jar to copy: every change (code or ID list) takes effect on the
next `./gradlew run`.

**First test:** on a maxed account, go somewhere with aggressive mobs over
level 63 — dark wizards won't do it, they're level 20/35 and correctly stay
visible for you. Try greater demons, black dragons, or the Catacombs of
Kourend. Low-level aggressive mobs staying visible is the double-level rule
working, not the plugin doing nothing.

## Editing the mob list

`src/main/resources/aggressive-ids.txt` — one NPC id per line, `#` lines are
comments. Add an id to hide another NPC type, delete a line to un-hide one.
A mistyped line skips itself and nothing else. Changes apply on next launch.

The list was generated from the osrsbox-db copy of the OSRS Wiki's monster
infoboxes (`aggressive = Yes`). That snapshot is from ~2021–22, so the
best-known post-2022 additions (Scurrius, Araxxor, Amoxliatl, Hueycoatl,
Yama, Shellbane gryphon, Wilderness hill giants) were hand-verified against
the live wiki and added on top — but other recent or future mobs may still
be missing until someone adds their ids (the wiki's Lookup by NPC id gives
them). A *missing* id always fails in the visible direction — a mob not in
the list is never hidden. (The reverse over-hiding cases — tolerance, and
listed mobs with no combat level — are called out under Known limitations.)

## Known limitations (deliberate — fixing them would bloat the plugin)

- **Minimap dots still show.** RuneLite's API gives plugins no way to hide
  an individual NPC's minimap dot. This is the one real leak: you'll see a
  yellow dot approach before the mob itself appears.
- **Sounds still play**, and a hidden ranged/magic mob's **projectile** can
  render for a moment before the mob itself appears.
- The **tolerance anchors are tracked, not read** — the game never tells
  the client where its two anchor tiles are, so the plugin infers them
  from your movement the same way the NPC Aggression Timer does. Right
  after a long teleport the second anchor is unknown until you move
  around; if you run straight back to where you teleported from, the
  tracked state is discarded rather than guessed.
- **God Wars Dungeon** faction aggression (god-item protection) is not
  modelled, and neither are quest/equipment-conditional mobs (greegrees,
  Vyre noble outfit, etc.). Same fails-safe direction in most cases; in GWD
  some low-level followers that *would* attack a maxed player stay visible,
  because the plugin can't tell the dungeon's rules from the open world's.
  Turn the tolerance outline off in GWD (see Settings).
- Listed mobs with **no combat level** (script/quest aggression) are
  treated as always able to aggro you, unless you've set a minimum level.
- Invisible mobs still **block your pathing** — that's server-side, no
  client plugin can change it.
- A menu that is **already open** keeps its entries until you close it;
  filtering applies to the menu as it's (re)built each tick, which covers
  hover text, left-click and freshly opened menus.

## Rules & risk — the honest version

- This is a **private sideload**. It is not reviewed, approved or endorsed
  by Jagex or RuneLite, and using it is at your own risk; nobody can promise
  "zero risk" for any unreviewed plugin, and Jagex's third-party guidelines
  are explicitly non-exhaustive.
- Context for why the risk is judged low: RuneLite is a Jagex-approved
  client, and its **built-in Entity Hider** hides NPCs with the same
  render-suppression mechanism. Ambush adds no menu entries, simulates no
  input, sends no packets, and only ever gives you *less* information —
  fights get harder, not easier.
- One real distinction: Ambush's **menu filtering would get it rejected
  from the RuneLite Plugin Hub**, because RuneLite bars "conditional menu
  entry removal based on NPC type" as a *hub review policy*. That policy is
  about what RuneLite will distribute, not a Jagex account rule — but it's
  why this will only ever be a sideload, never a hub plugin.
- Jagex's guidelines specifically restrict removing Attack options in
  **PvP** contexts (aimed at player targets; Ambush never touches player
  entries). If you're maximally risk-averse, don't use it in the
  Wilderness/PvP content.
- If Jagex or RuneLite guidance changes, stop using it and delete the folder.

Full design + review history: `REVIEW.md` (10 expert review passes for v1,
plus a 4-pass review cycle for the v2 rewrite).
