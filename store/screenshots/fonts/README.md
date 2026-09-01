# Caption fallback font

`Roboto-Variable.ttf` — Roboto, Apache License 2.0 (Google). Variable weight
axis 100–900, so it can match Kanit's medium/semibold in the caption band.

It is here because **Kanit has no Cyrillic glyphs**. Composing a Russian or
Ukrainian caption with Kanit renders every character as a tofu box, which the
byte-size and OCR checks do not catch — the frame is the right size and the
caption is simply unreadable. compose.py switches to this font for any caption
containing Cyrillic and keeps Kanit (the app's own face) everywhere else.
