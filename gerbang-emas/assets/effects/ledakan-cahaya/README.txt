ledakan-cahaya — Pixelbolt export

ledakan-cahaya.png: transparent RGBA sprite sheet
ledakan-cahaya.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
ledakan-cahaya.tres: Godot 4 SpriteFrames; it finds ledakan-cahaya.png in its own folder, so keep the two together
ledakan-cahaya.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
ledakan-cahaya.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './ledakan-cahaya.atlas.json');
player.play('impact');

Godot 4: copy ledakan-cahaya.png and ledakan-cahaya.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames ledakan-cahaya.tres and play("impact"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="ledakan-cahaya.css">
<span class="pf-ledakan-cahaya pf-ledakan-cahaya-impact"></span>

Phaser: in preload(), this.load.atlas('ledakan-cahaya', 'ledakan-cahaya.png', 'ledakan-cahaya.atlas.json');
In create(), this.add.sprite(0, 0, 'ledakan-cahaya', 'impact-0');

ledakan-cahaya.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
ledakan-cahaya.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
ledakan-cahaya.canvas.tres: a Godot 4 CanvasTexture of ledakan-cahaya.png and ledakan-cahaya.normal_y_up.png; ledakan-cahaya.lit.tres draws through it, so an AnimatedSprite2D with ledakan-cahaya.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes ledakan-cahaya.canvas.tres as its texture. Keep the four files together

Timing:
impact: 14 frames of 40 to 90 ms, 749 ms in all, plays once

Godot: ledakan-cahaya.tres: the frame times of animation impact share no step of 9 ms or more, so Godot gets fractional frame durations, kept as 32-bit floats: each frame plays within a ten-millionth of its length. Frame times in multiples of 10 ms are exact.
