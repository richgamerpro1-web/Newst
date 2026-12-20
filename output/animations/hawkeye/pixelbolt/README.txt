hawkeye — Pixelbolt export

hawkeye.png: transparent RGBA sprite sheet
hawkeye.atlas.json: TexturePacker-style frames, named animation sequences and Aseprite-style frame tags
hawkeye.tres: Godot 4 SpriteFrames; it finds hawkeye.png in its own folder, so keep the two together
hawkeye.css: CSS classes with per-frame timing
frames/: individual PNGs
animations/: animated PNGs (APNG)
hawkeye.pixel.json: editable source
player.js: dependency-free Canvas player
preview.html: open directly in a browser, or serve this folder

Canvas: import { SpritePlayer } from './player.js';
const player = await SpritePlayer.load(canvas, './hawkeye.atlas.json');
player.play('idle');

Godot 4: copy hawkeye.png and hawkeye.tres into one folder of your project, give an AnimatedSprite2D the Sprite Frames hawkeye.tres and play("idle"). Set the node's Texture Filter to Nearest for crisp pixels.

CSS: <link rel="stylesheet" href="hawkeye.css">
<span class="pf-hawkeye pf-hawkeye-idle"></span>

Phaser: in preload(), this.load.atlas('hawkeye', 'hawkeye.png', 'hawkeye.atlas.json');
In create(), this.add.sprite(0, 0, 'hawkeye', 'idle-0');

hawkeye.normal.png: the normal pass on the same grid, +Y down as Pixelbolt draws it
hawkeye.normal_y_up.png: the same with green flipped, as Godot and Unity read a normal map
hawkeye.canvas.tres: a Godot 4 CanvasTexture of hawkeye.png and hawkeye.normal_y_up.png; hawkeye.lit.tres draws through it, so an AnimatedSprite2D with hawkeye.lit.tres is shaded by PointLight2D and DirectionalLight2D nodes, and a Sprite2D takes hawkeye.canvas.tres as its texture. Keep the four files together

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
