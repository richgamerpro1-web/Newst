vision — Pixelbolt export

vision.png: transparent RGBA sprite sheet
vision.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
vision.tres: Godot 4 SpriteFrames; it finds vision.png in its own folder, so keep the two together
vision.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
vision.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './vision.atlas.json');
player.play('idle');

Godot 4: copy vision.png and vision.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames vision.tres and play("idle"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="vision.css">
<span class="pf-vision pf-vision-idle"></span>

Phaser: in preload(), this.load.atlas('vision', 'vision.png', 'vision.atlas.json');
In create(), this.add.sprite(0, 0, 'vision', 'idle-0');

vision.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
vision.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
vision.canvas.tres: a Godot 4 CanvasTexture of vision.png and vision.normal_y_up.png; vision.lit.tres draws through it, so an AnimatedSprite2D with vision.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes vision.canvas.tres as its texture. Keep the four files together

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
