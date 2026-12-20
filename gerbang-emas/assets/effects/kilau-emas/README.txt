kilau-emas — Pixelbolt export

kilau-emas.png: transparent RGBA sprite sheet
kilau-emas.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
kilau-emas.tres: Godot 4 SpriteFrames; it finds kilau-emas.png in its own folder, so keep the two together
kilau-emas.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
kilau-emas.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './kilau-emas.atlas.json');
player.play('kilau-emas');

Godot 4: copy kilau-emas.png and kilau-emas.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames kilau-emas.tres and play("kilau-emas"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="kilau-emas.css">
<span class="pf-kilau-emas pf-kilau-emas-kilau-emas"></span>

Phaser: in preload(), this.load.atlas('kilau-emas', 'kilau-emas.png', 'kilau-emas.atlas.json');
In create(), this.add.sprite(0, 0, 'kilau-emas', 'kilau-emas-0');

kilau-emas.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
kilau-emas.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
kilau-emas.canvas.tres: a Godot 4 CanvasTexture of kilau-emas.png and kilau-emas.normal_y_up.png; kilau-emas.lit.tres draws through it, so an AnimatedSprite2D with kilau-emas.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes kilau-emas.canvas.tres as its texture. Keep the four files together

Timing:
kilau-emas: 14 frames of 40 to 75 ms, 691 ms in all, plays once

Godot: kilau-emas.tres: the frame times of animation kilau-emas share no step of 9 ms or more, so Godot gets fractional frame durations, kept as 32-bit floats: each frame plays within a ten-millionth of its length. Frame times in multiples of 10 ms are exact.
