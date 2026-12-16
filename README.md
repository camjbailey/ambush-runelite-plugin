# Ambush

A RuneLite plugin that makes aggressive mobs invisible until one of them actually hits you.

If a mob would attack you when you get close, you do not see it. No model, no health bar, no hover text, no menu entry. It appears on the tick a hitsplat shows on your character (even a 0), or on the tick your own attack lands on it. Everything else about the game is unchanged.

## How it works

- A mob is hidden only if the OSRS Wiki lists it as aggressive. The list (1,862 NPC ids) is in `src/main/resources/aggressive-ids.txt`.
- Once your combat level is more than double a mob's level, it stops being aggressive in game, so it stays visible here too and can be attacked as normal. On a level 126 account, only aggressive mobs above level 63 can ever be hidden.
- The Wilderness ignores the double-level rule in game, so by default the plugin ignores it there too. A setting turns that off.
- Targeting you is not enough. The mob has to land a hit. Heal, poison and venom splats do not count.
- A mob fighting another player is visible while that fight is live. A damaged mob that breaks off and wanders away disappears again. With the "hide other players' opponents" setting on, those fights stay hidden too.
- Because a hidden mob has no menu entry, you cannot first-strike or lure one. It has to hit you before a fight can start, which makes safespotting noticeably harder.
- When a mob disappears (a fight ends, or you leave its area), its outline flashes red for one tick. There is no fade.
- After the game's 10-minute aggression tolerance lapses, hidden mobs reappear with a thin green outline. They are visible again because they are no longer a threat. Colour, width and an optional translucent fill are configurable.
- Tolerance is tracked the same way RuneLite's NPC Aggression Timer does it: two anchor areas, and the timer restarts when you leave both. The borders of both areas are drawn on the ground, red while the timer runs and green once it lapses. Anchor state is saved at logout and restored if you log back in on the same tile, so an idle logout does not reset the timer.
- Your own follower and thrall are never hidden.

## Settings

- **Min / Max mob level**: mobs outside the range are never hidden (0 = no limit).
- **Wilderness exempt**: on by default. The double-level rule and the tolerance outline do not apply in the Wilderness. Turn it off to use the same rules as everywhere else.
- **Hide other players' opponents**: on, a mob busy fighting someone else stays hidden until it breaks off and hits you. Off by default, so other players' fights are visible while they are live.
- **Show NPC-vs-NPC fights**: on, mobs fighting other NPCs (guards, quest fights) are visible while they fight. Off by default.
- **Tolerance outline**: turn it off in places where aggression never lapses (God Wars, boss areas), so lapsed mobs do not appear outlined while they are still fully aggressive in game.
- **Tolerance outline color / width**: the lapsed-aggression outline (default green, 1px), plus a **Tolerance fill** toggle that washes those mobs in a translucent version of the colour.
- **Disappear flash color / width**: the visible-to-invisible outline flash (default red, 2px).
- **Show aggression area lines**: draws the borders of the two tolerance areas, like the NPC Aggression Timer. Run past a line to reset the timer.

Hovering any setting in the panel shows its description as a tooltip.

## The mob list

`aggressive-ids.txt` has one NPC id per line. Lines starting with `#` are comments. Add an id to hide another NPC type, delete a line to stop hiding one. Changes apply on the next launch.

The list comes from the osrsbox-db copy of the OSRS Wiki monster infoboxes (`aggressive = Yes`), a snapshot from around 2021-22. Post-2022 additions (Scurrius, Araxxor, Amoxliatl, Hueycoatl, Yama, Shellbane gryphon, Wilderness hill giants) were checked against the live wiki and added by hand. Anything missing from the list is never hidden, so a gap in the list fails in the safe direction.

## Known limitations

- **Minimap dots still show.** RuneLite gives plugins no way to hide an individual NPC's minimap dot, so you will see a yellow dot walk up before the mob itself appears.
- **Sounds still play**, and a hidden ranged or magic mob's projectile can appear briefly before the mob does.
- **Tolerance anchors are inferred, not read.** The game never tells the client where its two anchor tiles are, so the plugin works them out from your movement, the same approach as the NPC Aggression Timer. Right after a long teleport the second anchor is unknown until you have moved around a bit.
- **God Wars Dungeon** faction aggression (god item protection) is not modelled, and neither are quest or equipment-conditional mobs (greegrees, Vyre noble outfit, and similar). In GWD some low-level followers that would attack a maxed player stay visible, because the plugin cannot tell the dungeon's rules from the open world's. The tolerance outline can be turned off for areas like that.
- Listed mobs with **no combat level** (script and quest aggression) are treated as always able to aggro you, unless you set a minimum level.
- Hidden mobs still **block your pathing**. That is server-side; no client plugin can change it.
- A menu that is **already open** keeps its entries until you close it. Filtering applies as the menu is rebuilt each tick, which covers hover text, left-click and freshly opened menus.

## Building

Standard RuneLite external plugin layout. `./gradlew run` starts a developer-mode client with the plugin loaded. Use JDK 17 or 21.
