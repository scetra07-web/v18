Snow Visuals 2.3.0

NEW IN 2.3.0
  Visuals fade in and out when you switch them; target effects, HUD widgets and lyric lines blend.
  Particle fields fade at their borders instead of popping.
  Coins: thick coins that turn all the way, sign on both faces, Solana picture on the black coin.
  Coins settings (right-click): Coin (all or one), Position (beside / orbit), Side, Size.
  Softer HUD panels, Foot Aura and Fire Rings, sliding menu switches.
  Not compiled against Minecraft or tested in game yet.

NEW IN 2.2.0
  New menu: bigger (independent of the GUI scale), 9 categories, search, several columns.
  Settings open on the right inside the menu (right-click or the three dots).
  12 visuals from Astolfo Visuals (sorted into the other categories, all off by default):
    Astolfo Wings, Line Glyphs, Cube Particles, Dash Trail, Diamond ESP, Dust Kill, Ragdoll,
    Projectile Trails, Custom Time, Aspect Ratio, Item Physics, Hand Position
  Not tested in game yet.

CREDITS
  The 12 visuals listed above are adapted from Astolfo Visuals by SRS (GPL-3.0-only),
  https://github.com/SRS-0/AstolfoVisuals, used with the owner's permission.

NEW IN 2.1.0
  Butterfly Knife: your own arm stays visible, new knife shape, press G for the animation
  (vanilla also uses G for Quick Actions, change one of them under Controls).
  Right-click settings of the knife: Size, Side, Height.
  Coins show the currency signs of Bitcoin, Solana and Litecoin.

NEW IN 2.0.0
  Menu button "Look: Dragon" turns on the new set in one click.
  Player: Plane Mount, Coins, Butterfly Knife. Combat: Fire Rings, Name Tags.
  Right-click settings: Wings (1 dragon, 2 classic), Devil Horns (2 antlers), Halo (2 flame),
  China Hat (2 gradient), Glass Body Color (2 full color), Trail (2 beams, 3 ground path),
  Top Bar (2 compact), Sky Color (5 cells, 6 purple clouds, 7 ember clouds).
  Own main menu (HUD -> "Client Menu" turns it off; "Vanilla Menu" shows the normal one).
  Menu texts follow the game language (English / German).
  Colors come from your two colors (Menu -> Colors).

  Not tested in game yet. TODO: 26.2 API pruefen -> mixin/HandMixin.java (Butterfly Knife).

NEW IN 1.9.0
  Ghost Souls: new look (glowing diamonds with long tails). Right-click: count, size, speed, tail, color.
  Fireflies: same look, flying freely around you. Right-click for the same settings.
  20 new visuals (off by default):
    Player: Flame Aura, Lightning Aura, Rune Circle, Floating Swords, Cat Ears, Ghost Pet
    Combat: Hit Shards, Target Chains, Target Arrow, Soul Rise, Kill Fireworks
    World:  Wind Streaks, Dandelion Seeds, Ground Mist
    Sky:    Nebula, Planets, Comet, Black Hole
    HUD:    Health Ring, Speed Lines
  The older visuals got visual upgrades, HUD widgets slide in and have a new frame.

NEW IN 1.8.1
  The whole mod is now in English. Your saved settings are kept.

NEW IN 1.8.0
  21 new visuals (off by default), bigger menu, Target HUD with skin head.
  Smooth rounded corners. HUD Editor (Menu -> HUD -> "HUD Editor").
  Player: Player Glow, Ghost Trail, Hide Armor. HUD: Hotkeys, Cooldowns.
  Marble sky: right-click Sky Color -> Style 4.

BUILDING
  Upload everything to your GitHub repo -> "Actions" tab -> "build" -> artifact "SnowVisuals" (the jar).

KEYS (can be changed in Minecraft under Controls)
  Right Shift   Menu
  K             Lyrics play/pause
  J             Restart lyrics

SKY LYRICS WITH SPOTIFY (Windows only, Spotify desktop app)
  Just start playing music in Spotify. Title and position are read automatically,
  no login needed. Pausing and seeking are followed.
  If the timing is off: "+0.5s" (lyrics earlier) / "-0.5s" (later), this is saved.
  Turn off: Menu -> "Sky Lyrics" -> "Spotify Sync".
  Title and artist of the current song are sent to lrclib.net.
  Not every song has synced lyrics there.

WITHOUT SPOTIFY (e.g. YouTube)
  Menu -> "Sky Lyrics" -> type the song name -> Search -> click the song,
  then start the song and press J at the same time.
  Your own .lrc files: config/snowvisuals/lyrics/
  The search uses lrclib.net (a manual search sends your search text).
  Your own color: Colors -> "Lyrics", then Look "Custom color".

New visuals are off by default, you turn them on in the menu.

NEW IN 1.3.0
  Right-clicking a visual with three dots opens its settings.
  New (off by default): Glass Body (Player, only visible with F5), Rain and
  Rain Ripples (World), Sky Color (Sky).
  FPS too low: lower Aurora -> Quality or Bands.
