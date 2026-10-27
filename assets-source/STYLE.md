# Better Spicy Farmers art direction

Representative generated sources use readable, orthographic pixel-art silhouettes. Plant stages progress from a small green sprout to a leafy mature form; ripe produce gets a distinct accent color. Items and sauce bottles use a one-pixel transparent margin after native downscaling. Bark uses warm reddish brown, foliage uses several earthy greens, chilli sauce uses vivid red, and the kettle uses dark iron with restrained brass trim.

The built-in image-generation tool produced the six-panel style sheet and individual representative sources on 2026-10-26. The active Codex session was user-authorized GPT-6-Sol; the built-in image engine does not expose its model identifier. The original PNGs are retained under `assets-source/generated/`, with prompts in `assets-source/PROVENANCE.md`. Native sprites are cropped from those originals, alpha cleaned and resized with nearest-neighbor sampling using `scripts/art/downscale.py`.

The requested cultivation, tree, sauce, kettle, and standalone Spice badge textures have native-size files. Static texture coverage and dimensions are checked locally; visual quality and HUD integration still require real Minecraft client review.
