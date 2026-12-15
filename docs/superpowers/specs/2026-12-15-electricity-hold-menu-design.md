# Electricity editor: a menu on a long press

Approved by the owner on 2026-12-15 ("Zrób to + dodaj usuń po przytrzymaniu kabla").

## Why

Deleting or duplicating a part took two steps: tap the part, then an icon in its sheet. The
owner asked for the faster way phones usually offer: hold the part and pick from a menu.

## What the player gets

- **Hold a part's body** (the long-press timeout, within the touch slop): a haptic tick and a
  small menu at the part with:
  - **Duplicate**, as the sheet's icon does;
  - **Label** when the part has none, **Edit label** when it has one: opens the part's sheet
    with the label field open, focused and the keyboard up;
  - **Delete** in the error colour.
  - An element whose item left the catalog offers only Delete, as its sheet does.
- **Hold a wire:** the same menu with only Delete.
- **Hold a port:** unchanged, the bubble with the socket's name.
- **Letting go** keeps the menu open. A pick acts and closes it; a tap outside or Back closes
  it and does nothing else.
- **Moving the finger on** after the menu appeared closes it, and the gesture goes on as
  before: a part follows the finger, a wire's hold pans the board.
- **Wire mode:** a hold names the port a tap there would tap, as now; elsewhere on a part or
  a wire it opens the menu.
- The sheet's header icons stay.

## Approaches

1. **Menu on the hold, kept open after release** (picked). The menu answers the hold at once,
   so the player sees it before deciding to drag. Moving on closes it, so dragging stays one
   gesture.
2. Menu only on release after a hold. Simpler gesture code, but nothing shows while the
   finger is down, and a hold that turns into a drag would need a rule about when the menu
   comes.
3. A context sheet instead of a menu. Heavier, and the element sheet already is that.

## Decided

- The menu is Material 3's `DropdownMenu` with leading icons, as the editor's overflow menu,
  anchored on the node (on the press point for a wire); it opens below and flips above when
  there is no room.
- A hold does not select the part, so no sheet slides up under the menu.
- A release past the timeout before any move told the time is a hold too, now with the tick
  and the menu (the port bubble has nothing to show once the finger is gone).
- One new string, "Edit label", in all eight locales.

## Left to the builder

Icons, menu offsets, and how the label request reaches the sheet.

## Not in scope

TalkBack actions for the menu: the sheet offers the same actions to TalkBack today.
