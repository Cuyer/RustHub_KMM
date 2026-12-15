# Electricity board: signal ports, switch lights and lamp glow

Approved by the owner on 2026-12-15: the three marks below, with "switchable" meaning parts
that have their own on/off switch.

## Why

On the board every power socket is the same yellow square, so a player cannot tell a socket
that powers a part from one that only commands it (a switch's Switch On) or reports on it (a
battery's Fully Charged). Nothing showed whether a switch is on, or whether a lamp lights.

## What the player gets

1. **Signal sockets.** Inputs that command a part (triggers) and outputs that report its state
   (status) are violet diamonds; power stays a yellow square and water a blue circle. Shape and
   colour both differ, so the mark does not rest on colour alone. The bubble a hold shows adds
   a second line: "Trigger" or "Status signal".
   - Triggers: Switch On, Switch Off, Toggle, Toggle On, Toggle Play, Turn On, Turn Off, Set,
     Reset, Reset Counter, Increment Counter, Decrement Counter, Open, Close, Lower, Call
     Elevator, Force Start, Force Stop, Invert Mode, Block Passthrough, Frame 1 to Frame 5.
   - Status: Fully Charged, Has Target, Low Ammo, No Ammo, Needs Stirring, Call Passthrough.
   - The catalog has no socket role, so the role comes from these names (as the engine doc's
     inventory calls them); an unknown name is power.
2. **Switch light.** A part with its own on/off switch (those whose sheet offers "Switched
   on": Switch, Smart Switch, Fluid Switch & Pump, Small Generator) shows a small light on the
   right of its node, green when on and grey when off. It follows the engine's reading, and
   the part's start setting before the first reading.
3. **Lamp glow.** A lamp that has power glows softly behind its node; one without power does
   not. Coloured lamps glow in their colour (the red, green and blue industrial wall lights,
   the siren light red, the flasher amber, fluorescent lights cool white, neon signs pink,
   the rest warm white). The flasher, siren and strobe lights blink with the flow animation.

## Approaches

- **Names list in the editor** (picked): small, testable, no catalog or schema change.
- Roles in the catalog: the catalog comes from the server and has no such field.
- Roles from the engine's classes: the engine knows behaviour per class, not per socket name,
  and the board should not reach into it.

## Decided

- The light sits at the node's 3 o'clock, which sockets never take (inputs use the top half,
  outputs the bottom half).
- A lamp glows when its reading is powered and it receives power.
- Two new strings, "Trigger" and "Status signal", in all eight locales.

## Not in scope

TalkBack: socket nodes do not announce the role yet.
