# Adding to the Genesis Hearts+ guide

Each tab in the guide is one JSON file in
`src/main/resources/assets/genesis_hearts/guide/`. To add a tab, add a file there.
To change a tab, edit its file. The text itself lives in
`src/main/resources/assets/genesis_hearts/lang/en_us.json`. JSON files only hold *keys*
that point at that text, so any wording change happens in the lang file.

No Java changes are needed. In a dev client, press **F3+T** to reload resources, then
reopen the guide. A file with a mistake is skipped, and the game log says why
(`Skipping guide tab ...`).

## Tab file

```json
{
  "order": 45,
  "title": "guide.genesis_hearts.tab.my_new_tab",
  "icon": "minecraft:diamond",
  "complete_when": { "vitality_tier": 2 },
  "locked_unless": { "vitality_tier": 1 },
  "locked_text": "guide.genesis_hearts.locked.my_new_tab",
  "content": [ ... ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `order` | no (default 1000) | Tabs are sorted by this, lowest first. The built-in tabs use 10, 20, 30… so there is room in between. |
| `title` | yes | Lang key for the tab name. |
| `icon` | no (default book) | Item shown on the tab. |
| `complete_when` | no | Condition. When true, the tab gets a green ✔. |
| `locked_unless` | no | Condition. When false, the tab is greyed out with a lock and shows `locked_text` instead of its content (spoiler mode). |
| `locked_text` | no | Lang key shown while locked. Defaults to a generic "???" message. |
| `content` | yes | List of content blocks, drawn top to bottom. |

### Conditions

- `{ "vitality_tier": 2 }`: the player has unlocked at least 2 Vitality ages.
- `{ "advancement": "genesis:age/tools/iron" }`: the player has that advancement (any Genesis age works). It only works for advancements the client can see, meaning ones that have a display.

## Content blocks

```json
{ "type": "heading", "text": "lang.key" }
{ "type": "text",    "text": "lang.key" }
{ "type": "status" }
```

- `heading`: bold dark-red title.
- `text`: a word-wrapped paragraph. Use `\n` in the lang text for line breaks and `§l` (bold), `§r` (reset), `§2` (green) and similar codes for formatting.
- `status`: the player's live heart numbers and what to do next.

### Recipes

A shaped recipe uses the same layout as a recipe file, with spaces for empty slots:

```json
{
  "type": "recipe",
  "label": "guide.genesis_hearts.label.vessel",
  "pattern": [" S ", "SAS", " S "],
  "key": { "S": "genesis_hearts:vital_shard", "A": "minecraft:golden_apple" },
  "result": "genesis_hearts:vessel_kindled"
}
```

A shapeless recipe is just a list of items:

```json
{
  "type": "recipe",
  "label": "guide.genesis_hearts.label.crystal",
  "ingredients": ["genesis_hearts:vital_shard", "minecraft:gold_ingot"],
  "result": "genesis_hearts:crystal_kindled"
}
```

Recipes that come one after another sit side by side when there is room. Hovering over
any item shows its tooltip.

**Note:** the guide's recipes are a picture only. If you change a real recipe in
`data/genesis_hearts/recipe/`, update the guide file to match.

## Adding a new kind of block

New block types (images, item lists and so on) are added in
`src/client/java/com/genesishearts/client/guide/GuideTab.java` (parsing) and
`GuideScreen.layout()` (drawing).
