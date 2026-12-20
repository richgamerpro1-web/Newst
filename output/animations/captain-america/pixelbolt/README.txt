captain-america — Pixelbolt export

captain-america.png: transparent RGBA sprite sheet
captain-america.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
captain-america.tres: Godot 4 SpriteFrames; it finds captain-america.png in its own folder, so keep the two together
captain-america.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
captain-america.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './captain-america.atlas.json');
player.play('idle');

Godot 4: copy captain-america.png and captain-america.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames captain-america.tres and play("idle"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="captain-america.css">
<span class="pf-captain-america pf-captain-america-idle"></span>

Phaser: in preload(), this.load.atlas('captain-america', 'captain-america.png', 'captain-america.atlas.json');
In create(), this.add.sprite(0, 0, 'captain-america', 'idle-0');

captain-america.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
captain-america.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
captain-america.canvas.tres: a Godot 4 CanvasTexture of captain-america.png and captain-america.normal_y_up.png; captain-america.lit.tres draws through it, so an AnimatedSprite2D with captain-america.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes captain-america.canvas.tres as its texture. Keep the four files together

Timing:
idle: 8 frames of 125 ms (8 fps)
walk: 8 frames of 100 ms (10 fps)
run: 6 frames of 71 ms (14.08 fps)
jump: 8 frames of 83 ms (12.05 fps), plays once
land: 6 frames of 83 ms (12.05 fps), plays once
move: 8 frames of 100 ms (10 fps)
attack: 8 frames of 71 ms (14.08 fps), plays once
special: 10 frames of 83 ms (12.05 fps)
ultimate: 14 frames of 71 ms (14.08 fps), plays once
