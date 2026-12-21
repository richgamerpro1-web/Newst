scarlet-witch — Pixelbolt export

scarlet-witch.png: transparent RGBA sprite sheet
scarlet-witch.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
scarlet-witch.tres: Godot 4 SpriteFrames; it finds scarlet-witch.png in its own folder, so keep the two together
scarlet-witch.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
scarlet-witch.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './scarlet-witch.atlas.json');
player.play('idle');

Godot 4: copy scarlet-witch.png and scarlet-witch.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames scarlet-witch.tres and play("idle"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="scarlet-witch.css">
<span class="pf-scarlet-witch pf-scarlet-witch-idle"></span>

Phaser: in preload(), this.load.atlas('scarlet-witch', 'scarlet-witch.png', 'scarlet-witch.atlas.json');
In create(), this.add.sprite(0, 0, 'scarlet-witch', 'src-b');

scarlet-witch.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
scarlet-witch.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
scarlet-witch.canvas.tres: a Godot 4 CanvasTexture of scarlet-witch.png and scarlet-witch.normal_y_up.png; scarlet-witch.lit.tres draws through it, so an AnimatedSprite2D with scarlet-witch.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes scarlet-witch.canvas.tres as its texture. Keep the four files together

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
