war-machine — Pixelbolt export

war-machine.png: transparent RGBA sprite sheet
war-machine.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
war-machine.tres: Godot 4 SpriteFrames; it finds war-machine.png in its own folder, so keep the two together
war-machine.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
war-machine.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './war-machine.atlas.json');
player.play('idle');

Godot 4: copy war-machine.png and war-machine.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames war-machine.tres and play("idle"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="war-machine.css">
<span class="pf-war-machine pf-war-machine-idle"></span>

Phaser: in preload(), this.load.atlas('war-machine', 'war-machine.png', 'war-machine.atlas.json');
In create(), this.add.sprite(0, 0, 'war-machine', 'src-b');

war-machine.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
war-machine.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
war-machine.canvas.tres: a Godot 4 CanvasTexture of war-machine.png and war-machine.normal_y_up.png; war-machine.lit.tres draws through it, so an AnimatedSprite2D with war-machine.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes war-machine.canvas.tres as its texture. Keep the four files together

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
