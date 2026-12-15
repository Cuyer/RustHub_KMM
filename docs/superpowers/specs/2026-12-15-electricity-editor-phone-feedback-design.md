# Electricity editor: phone feedback (design)

2026-12-15. A short design for seven changes the owner asked for after using the editor
(Plan 3a) on a Samsung S942B. Approved in conversation; the owner picked approach A for the
buttons. It changes the spec's bottom bar (spec §4, `editor-style.html`) by the owner's
decision.

## Intent

Make the editor comfortable on a phone: ports that say what they are, more board and fewer
big buttons, controls that match Farming, and no field open until the player wants it.

## Changes

1. **Port names.** Holding a port for the long-press timeout gives a haptic tick and a
   bubble with the socket's name (the catalog's name, as in game: "Power In", "Switch On").
   - Release hides it and selects nothing.
   - Moving after the hold carries on as a wire drag from that port.
   - While a wire is dragged, the bubble names the lit port under the finger.
   - In Wire mode, the bubble names the pending port.
2. **Solar panels read in edit mode.** A bug, not a feature: the engine's solar panel first
   reads the sun after `SOLAR_FIRST_SUN_UPDATE_SECONDS` (9 s), and edit-mode readings stopped
   at 2 s, so a solar panel always read 0 rW. When a plan holds a solar panel, the readings
   run until one second after that first update (10 s). Other plans keep 2 s.
3. **Floating buttons replace "+ Element" and "Wire"** (approach A).
   - A column at the board's bottom end: a small toggle FAB for Wire mode above a
     `ToggleFloatingActionButton` that shows "+" and morphs to "X" while the palette is open.
   - "+" opens the palette (from any other sheet); "X" closes it.
   - On a phone the column rides on the bottom sheet's top edge, so it stays in view.
   - Beside the side panel it sits in the board's corner.
   - The bottom bar keeps only the message line and the summary strip, so the board grows.
4. **Steppers match Farming's `CountStepper`.** "− | value | +" as one connected
   `ButtonGroup` row, with the label above. The value plate is an editable number field,
   because timers go to 86 400 s.
5. **Delete and Duplicate become icons** (bin, copy) at the right of the sheet header. The
   wire sheet gets only the bin. Undo covers a mistaken tap, so there is no confirmation.
6. **Palette animations.** Tiles fade and move with `animateItem()` when the search or the
   category changes, and the phone sheet animates its height.
7. **Labels are opt-in.** A part without a label shows a "+ Label" text button. A tap shows
   the field, focused, with the keyboard up. A part with a label shows the field. Clearing it
   and leaving the field brings the button back.

## Approaches for the buttons

- **A, two FABs riding on the sheet (picked).** Closest to what the owner described; the
  "+" to "X" morph needs the FAB in view while the palette is open, which riding on the
  sheet's edge gives.
- **B, a floating toolbar** (Wire, Undo, Redo, with "+" at its end). It gathers more actions
  but rebuilds the top bar too.
- **A FAB menu** ("+" expanding into Element and Wire) was dropped: Wire must stay one tap
  away and show whether it is on.

## Non-goals

- No change to simulation mode, sharing or ads (Plans 3b and 4).
- Socket names are not translated: they are the game's own labels.

## Left to the builder

- The bubble's look: M3 plain-tooltip colours (inverse surface), placed above the port and
  kept inside the board.
- New strings in all eight locales: "+ Label" and the X state's description, if no existing
  string fits.
- Tests first for the pure parts: the solar run length, the port a hold or a hover names,
  and the label button's visibility rule.
