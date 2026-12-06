package com.genesishearts.client.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * One tab of the guide, loaded from {@code assets/<namespace>/guide/<name>.json}.
 * See {@code GUIDE_FORMAT.md} in the project root for the file format.
 */
public record GuideTab(
	Identifier id,
	int order,
	Component title,
	ItemStack icon,
	@Nullable GuideCondition completeWhen,
	@Nullable GuideCondition lockedUnless,
	Component lockedText,
	List<Element> content
) {
	public sealed interface Element permits Heading, Text, Recipe, Status, ToolProgress, Codex {}

	public record Heading(Component text) implements Element {}

	public record Text(Component text) implements Element {}

	/** A crafting grid: cells are read left to right, {@code columns} per row; empty stacks are blank. */
	public record Recipe(Component label, List<ItemStack> cells, int columns, ItemStack result) implements Element {
		public int rows() {
			return (this.cells.size() + this.columns - 1) / this.columns;
		}
	}

	/** The player's live heart status. */
	public record Status() implements Element {}

	/** Live progress toward each Tools age. */
	public record ToolProgress() implements Element {}

	/** The player's Arcane Codex: points, and every enchantment learned with its level. */
	public record Codex() implements Element {}

	public static GuideTab parse(Identifier id, JsonObject json) {
		int order = json.has("order") ? json.get("order").getAsInt() : 1000;
		Component title = Component.translatable(string(json, "title"));
		ItemStack icon = json.has("icon") ? item(json.get("icon").getAsString()) : new ItemStack(Items.BOOK);
		GuideCondition complete = json.has("complete_when") ? GuideCondition.parse(json.getAsJsonObject("complete_when")) : null;
		GuideCondition locked = json.has("locked_unless") ? GuideCondition.parse(json.getAsJsonObject("locked_unless")) : null;
		Component lockedText = Component.translatable(json.has("locked_text") ? json.get("locked_text").getAsString() : "guide.genesis_hearts.locked");

		List<Element> content = new ArrayList<>();
		for (JsonElement el : json.getAsJsonArray("content")) {
			content.add(element(el.getAsJsonObject()));
		}
		return new GuideTab(id, order, title, icon, complete, locked, lockedText, List.copyOf(content));
	}

	private static Element element(JsonObject json) {
		String type = string(json, "type");
		return switch (type) {
			case "heading" -> new Heading(Component.translatable(string(json, "text")));
			case "text" -> new Text(Component.translatable(string(json, "text")));
			case "status" -> new Status();
			case "tool_progress" -> new ToolProgress();
			case "codex" -> new Codex();
			case "recipe" -> recipe(json);
			default -> throw new JsonParseException("Unknown content type '" + type + "'");
		};
	}

	private static Recipe recipe(JsonObject json) {
		Component label = json.has("label") ? Component.translatable(json.get("label").getAsString()) : Component.empty();
		ItemStack result = item(string(json, "result"));
		List<ItemStack> cells = new ArrayList<>();
		int columns;
		if (json.has("pattern")) {
			// Same layout as a shaped recipe file: rows of characters, a key, and spaces for empty slots.
			JsonArray pattern = json.getAsJsonArray("pattern");
			JsonObject key = json.getAsJsonObject("key");
			columns = 0;
			for (JsonElement row : pattern) {
				columns = Math.max(columns, row.getAsString().length());
			}
			for (JsonElement row : pattern) {
				String line = row.getAsString();
				for (int i = 0; i < columns; i++) {
					char c = i < line.length() ? line.charAt(i) : ' ';
					if (c == ' ') {
						cells.add(ItemStack.EMPTY);
					} else if (key.has(String.valueOf(c))) {
						cells.add(item(key.get(String.valueOf(c)).getAsString()));
					} else {
						throw new JsonParseException("Pattern symbol '" + c + "' is not in the key");
					}
				}
			}
		} else {
			// Shapeless: just a list of ingredients, shown three per row.
			for (JsonElement ingredient : json.getAsJsonArray("ingredients")) {
				cells.add(item(ingredient.getAsString()));
			}
			columns = Math.min(3, Math.max(1, cells.size()));
		}
		return new Recipe(label, List.copyOf(cells), columns, result);
	}

	private static String string(JsonObject json, String field) {
		if (!json.has(field)) {
			throw new JsonParseException("Missing '" + field + "'");
		}
		return json.get(field).getAsString();
	}

	private static ItemStack item(String id) {
		Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id))
			.orElseThrow(() -> new JsonParseException("Unknown item '" + id + "'"));
		return new ItemStack(item);
	}
}
