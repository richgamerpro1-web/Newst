petir-emas-thor — Pixelbolt export

petir-emas-thor.png: transparent RGBA sprite sheet
petir-emas-thor.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
petir-emas-thor.tres: Godot 4 SpriteFrames; it finds petir-emas-thor.png in its own folder, so keep the two together
petir-emas-thor.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
petir-emas-thor.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './petir-emas-thor.atlas.json');
player.play('petir-emas-thor');

Godot 4: copy petir-emas-thor.png and petir-emas-thor.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames petir-emas-thor.tres and play("petir-emas-thor"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="petir-emas-thor.css">
<span class="pf-petir-emas-thor pf-petir-emas-thor-petir-emas-thor"></span>

Phaser: in preload(), this.load.atlas('petir-emas-thor', 'petir-emas-thor.png', 'petir-emas-thor.atlas.json');
In create(), this.add.sprite(0, 0, 'petir-emas-thor', 'petir-emas-thor-0');

petir-emas-thor.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
petir-emas-thor.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
petir-emas-thor.canvas.tres: a Godot 4 CanvasTexture of petir-emas-thor.png and petir-emas-thor.normal_y_up.png; petir-emas-thor.lit.tres draws through it, so an AnimatedSprite2D with petir-emas-thor.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes petir-emas-thor.canvas.tres as its texture. Keep the four files together

Timing:
petir-emas-thor: 13 frames of 40 to 90 ms, 697 ms in all, plays once

Godot: petir-emas-thor.tres: the frame times of animation petir-emas-thor share no step of 9 ms or more, so Godot gets fractional frame durations, kept as 32-bit floats: each frame plays within a ten-millionth of its length. Frame times in multiples of 10 ms are exact.
