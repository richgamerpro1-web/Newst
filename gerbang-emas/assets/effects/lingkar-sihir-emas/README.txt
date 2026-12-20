lingkar-sihir-emas — Pixelbolt export

lingkar-sihir-emas.png: transparent RGBA sprite sheet
lingkar-sihir-emas.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
lingkar-sihir-emas.tres: Godot 4 SpriteFrames; it finds lingkar-sihir-emas.png in its own folder, so keep the two together
lingkar-sihir-emas.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
lingkar-sihir-emas.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './lingkar-sihir-emas.atlas.json');
player.play('lingkar-sihir-emas');

Godot 4: copy lingkar-sihir-emas.png and lingkar-sihir-emas.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames lingkar-sihir-emas.tres and play("lingkar-sihir-emas"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="lingkar-sihir-emas.css">
<span class="pf-lingkar-sihir-emas pf-lingkar-sihir-emas-lingkar-sihir-emas"></span>

Phaser: in preload(), this.load.atlas('lingkar-sihir-emas', 'lingkar-sihir-emas.png', 'lingkar-sihir-emas.atlas.json');
In create(), this.add.sprite(0, 0, 'lingkar-sihir-emas', 'lingkar-sihir-emas-0');

lingkar-sihir-emas.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
lingkar-sihir-emas.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
lingkar-sihir-emas.canvas.tres: a Godot 4 CanvasTexture of lingkar-sihir-emas.png and lingkar-sihir-emas.normal_y_up.png; lingkar-sihir-emas.lit.tres draws through it, so an AnimatedSprite2D with lingkar-sihir-emas.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes lingkar-sihir-emas.canvas.tres as its texture. Keep the four files together

Timing:
lingkar-sihir-emas: 21 frames of 70 ms (14.29 fps), plays once
