# Thaumic Tracker: tracking your research

[Русский](guide-ru.md) · [Home](../README.md)

Choose an entry in the Thaumonomicon and follow its requirements while
gathering items or working at your base.

- [Installation](#installation)
- [Your first tracked entry](#your-first-tracked-entry)
- [Reading the panel](#reading-the-panel)
- [Controls](#controls)
- [Switching and stopping tracking](#switching-and-stopping-tracking)
- [Saving your selection](#saving-your-selection)
- [Custom research](#custom-research)
- [Troubleshooting](#troubleshooting)

## Installation

1. Download the regular mod JAR from
   [Releases](https://github.com/BMProjects-Development/Thaumic-Tracker/releases/latest).
   Choose the file matching your Minecraft and loader version.
2. Put it in your Minecraft instance's `mods` folder alongside Thaumaturge and
   its required dependencies.
3. Start the client and open a world or server.

In multiplayer, install Thaumic Tracker on each client that wants the panel.
The server does not need the tracker. KubeThaum is optional.

For updates, choose a Tracker release compatible with your Thaumaturge release;
see the [release history](../changelogs/README.md). Saved selections are kept.

The `-sources.jar` is for developers. The ZIP includes the playable JAR in `mods/`,
these guides, and release history; extract it before installing the JAR.

## Your first tracked entry

1. Join a world or server and open the Thaumonomicon.
2. Open the research entry you want to follow.
3. Find the small pin ribbon at the **bottom edge of the left page**.
   Hover over it to see **Track research**.
4. Click the ribbon and close the book.

A compact panel appears on the right with the research title, current stage
and requirements. The selected entry's ribbon changes appearance. Selecting
an entry also shows the panel if you had hidden it with its hotkey.

For example, an entry needs four iron ingots, a theory note and completed
prerequisite research. The panel shows all three requirements. With two
ingots in your inventory, the item row reads `2 / 4`. After you collect four,
that row gains a green check mark.

## Reading the panel

The panel refreshes every ten client ticks, about twice per second during
normal play. Green check marks indicate requirements that are currently met.

| Requirement | What the tracker checks |
| --- | --- |
| Items | Matching items in your inventory, including item tags and required components. The count is capped at the required amount. |
| Crafting | Thaumaturge's own crafting check, including stored craft history. This is a satisfied/unsatisfied check, not a separate craft counter. |
| Research | Whether prerequisite research is complete. |
| Theory | Whether the required theory note has been learned. Carrying the note alone is insufficient. |
| Observation | Whether the aspect is discovered and enough points are available in its aspect pool. Undiscovered aspect names remain hidden. |

When all requirements are met, **open the Thaumonomicon and advance the stage
there**. The tracker does not submit items or complete research for you.
It then displays the next stage automatically. Completed research remains
selected with a completion message until you switch entries or stop tracking.

Removing required items from your inventory can clear their check marks on
the next refresh. The panel reflects your current state.

For vis crystals, the required aspect matters as well as the item itself.
Recipe ingredients and multiblock diagrams are viewed in the book; the panel
lists the requirements for advancing the research stage.

## Controls

| Default key | Action |
| --- | --- |
| **J** | Show or hide the panel without clearing the selection. |
| **]** | Show the next page of a long requirement list. |
| **K** | Open the panel position editor. |

Change the bindings in **Options → Controls → Key Binds → Thaumic Tracker**.
Use the keys while playing with menus closed. The page indicator appears
only when there are multiple pages and shows the configured page key.
A new research stage returns the list to its first page.

To move the panel, press **K** in-game and drag it with the left mouse button.
Close the editor with **Done** or **Esc** to save. Use **Reset position** to
return the panel to the upper right. You can move the example panel before
pinning any research. The position applies across worlds and adapts when you
resize the window or change Minecraft's GUI scale.

During play, the panel hides while other screens are open, the F3 overlay is
shown, or the HUD is hidden with F1. If the panel has too little room, lower
Minecraft's GUI scale or enlarge the window.

## Switching and stopping tracking

To switch entries, open a different entry and click its ribbon. Only one
entry is tracked; the new selection replaces the previous one.

To clear the selection, open the selected entry and click its ribbon again.
Its tooltip now says **Stop tracking**. To hide the panel temporarily and keep
the selection, use **J** instead.

## Saving your selection

Selection is saved separately for each world/server and player account in
`config/thaumictracker.json`. Rejoining restores it. World paths and server
addresses are hashed for the stored selection keys. Moving a single-player
world to a different folder or using a different server address can create
a separate selection.

Panel visibility is global. Press **J** or select an entry again to show a
hidden panel. To reset all preferences, close Minecraft, back up
`config/thaumictracker.json`, and remove it. The file is recreated when
preferences are next saved.

## Custom research

Datapack and KubeThaum research uses the same native Thaumaturge registry.
Open a custom entry and pin it like a built-in entry. No tracker scripts or
additional configuration are needed.

For example, a pack author can add an entry requiring planks and a completed
prerequisite. Once the pack has loaded the entry, players can select it and
follow both requirements on the panel.

The tracker follows current Thaumaturge data and progress. It does not change
when custom research loads or how stages work. If a pack update removes a
selected entry, select another existing entry.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| No pin ribbon | Open an entry detail page, not the category overview. Confirm Thaumaturge and Thaumic Tracker are installed on the client. |
| No panel | Select an entry, close screens, press J and hide F3. Check key conflicts and GUI scale. |
| A requirement seems satisfied but is unchecked | Compare the book. Item components, learned notes and aspect-pool points matter; a similar item or an unlearned note may not qualify. |
| All requirements met but the stage has not changed | Advance the stage in the Thaumonomicon. Submission is not automatic. |
| A title appears as a translation key | Install the custom entry's client translations or fix its language data. |
| Saved selection is missing | Check whether the account, world folder or server address changed. Select the entry again. |

For other problems, [open an issue](https://github.com/BMProjects-Development/Thaumic-Tracker/issues)
with versions, steps to reproduce, a screenshot if useful, and relevant lines
from `logs/latest.log`.
