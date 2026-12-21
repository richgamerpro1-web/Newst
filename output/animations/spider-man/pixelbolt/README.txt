spider-man — Pixelbolt export

spider-man.png: transparent RGBA sprite sheet
spider-man.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
spider-man.tres: Godot 4 SpriteFrames; it finds spider-man.png in its own folder, so keep the two together
spider-man.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
spider-man.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './spider-man.atlas.json');
player.play('idle');

Godot 4: copy spider-man.png and spider-man.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames spider-man.tres and play("idle"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="spider-man.css">
<span class="pf-spider-man pf-spider-man-idle"></span>

Phaser: in preload(), this.load.atlas('spider-man', 'spider-man.png', 'spider-man.atlas.json');
In create(), this.add.sprite(0, 0, 'spider-man', 'idle-0');

spider-man.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
spider-man.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
spider-man.canvas.tres: a Godot 4 CanvasTexture of spider-man.png and spider-man.normal_y_up.png; spider-man.lit.tres draws through it, so an AnimatedSprite2D with spider-man.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes spider-man.canvas.tres as its texture. Keep the four files together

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
