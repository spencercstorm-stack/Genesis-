package com.genesishearts.enchanting;

import com.genesishearts.GenesisHearts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.core.component.DataComponents;

/**
 * The reworked enchanting table: an item slot (gear to enchant, or an enchanted book to learn), a turn-in slot for lapis
 * and amethyst, and the player's inventory. Everything else happens through {@link EnchanterNetwork} actions, checked
 * here on the server.
 */
public class EnchanterMenu extends AbstractContainerMenu {
	public static final int ITEM_X = 39, ITEM_Y = 25;
	public static final int TURN_IN_X = 9, TURN_IN_Y = 95;
	public static final int INV_X = 8, INV_Y = 153;
	public static final int ITEM_SLOT = 0, TURN_IN_SLOT = 1;

	private final Container table;
	private final ContainerLevelAccess access;
	private final DataSlot shelves = DataSlot.standalone();
	private final Player player;

	/** Client side. */
	public EnchanterMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, ContainerLevelAccess.NULL);
	}

	public EnchanterMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
		super(GenesisHearts.ENCHANTER_MENU, containerId);
		this.access = access;
		this.player = inventory.player;
		this.table = new SimpleContainer(2) {
			@Override
			public void setChanged() {
				super.setChanged();
				EnchanterMenu.this.slotsChanged(this);
			}
		};
		Level level = inventory.player.level();
		this.addSlot(new Slot(this.table, ITEM_SLOT, ITEM_X, ITEM_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return canHold(level, stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		this.addSlot(new Slot(this.table, TURN_IN_SLOT, TURN_IN_X, TURN_IN_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return Codex.turnInValue(stack) > 0;
			}
		});
		this.addStandardInventorySlots(inventory, INV_X, INV_Y);
		access.execute((lvl, pos) -> this.shelves.set(countShelves(lvl, pos)));
		this.addDataSlot(this.shelves);
	}

	/** Gear any enchantment can go on, an enchanted book to learn from, or a plain book to research with. */
	public static boolean canHold(Level level, ItemStack stack) {
		if (stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.BOOK)) {
			return true;
		}
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
			.anyMatch(e -> !Codex.isCurse(e) && e.value().isSupportedItem(stack));
	}

	/** How much a block adds to the library: a bookshelf 1, a full chiseled bookshelf 2. */
	public static int shelfValue(BlockState state) {
		if (state.is(Blocks.CHISELED_BOOKSHELF)) {
			for (BooleanProperty slot : ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) {
				if (!state.getValue(slot)) {
					return 0;
				}
			}
			return 2;
		}
		return state.is(BlockTags.ENCHANTMENT_POWER_PROVIDER) ? 1 : 0;
	}

	/** The library: every shelf within 7 blocks of the table, from 1 below to 4 above. */
	public static int countShelves(Level level, BlockPos pos) {
		int count = 0;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		int r = Codex.LIBRARY_RADIUS;
		for (int dy = -Codex.LIBRARY_BELOW; dy <= Codex.LIBRARY_ABOVE; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					count += shelfValue(level.getBlockState(at.setWithOffset(pos, dx, dy, dz)));
				}
			}
		}
		return Math.min(count, Short.MAX_VALUE);
	}

	public int shelves() {
		return this.shelves.get();
	}

	public ItemStack item() {
		return this.table.getItem(ITEM_SLOT);
	}

	public ItemStack turnIn() {
		return this.table.getItem(TURN_IN_SLOT);
	}

	// ---- actions (server side) ----------------------------------------------------------------------------------

	/** Lapis or amethyst in the turn-in slot becomes Arcane Points. */
	public void convert(ServerPlayer player) {
		ItemStack stack = turnIn();
		int value = Codex.turnInValue(stack) * stack.getCount();
		if (value <= 0) {
			return;
		}
		this.table.setItem(TURN_IN_SLOT, ItemStack.EMPTY);
		Codex.addPoints(player, value);
		pointsSound(player);
		message(player, Component.translatable("enchanter.genesis_hearts.converted", value));
	}

	/** Reads the enchanted book in the item slot: new enchantments go into the Codex at level I, known ones become points. */
	public void learnBook(ServerPlayer player) {
		ItemStack book = item();
		if (!book.is(Items.ENCHANTED_BOOK)) {
			return;
		}
		ItemEnchantments stored = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
		if (stored.isEmpty()) {
			return;
		}
		List<Component> learnedNames = new ArrayList<>();
		int points = 0;
		for (Holder<Enchantment> enchantment : stored.keySet()) {
			if (Codex.learned(player, enchantment) == 0) {
				Codex.setLearned(player, enchantment, 1);
				learnedNames.add(enchantment.value().description());
			} else {
				points += Codex.DUPLICATE_BOOK_POINTS;
			}
		}
		this.table.setItem(ITEM_SLOT, ItemStack.EMPTY);
		if (points > 0) {
			Codex.addPoints(player, points);
			pointsSound(player);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
		if (!learnedNames.isEmpty()) {
			player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
			message(player, Component.translatable("enchanter.genesis_hearts.learned", learnedNames.getFirst()));
		} else {
			message(player, Component.translatable("enchanter.genesis_hearts.converted", points));
		}
	}

	/** The free first enchantment: one of the {@link Codex#GIFTS}, once. */
	public void takeGift(ServerPlayer player, String id) {
		if (Codex.giftTaken(player) || !Codex.GIFTS.contains(id)) {
			return;
		}
		Optional<Holder.Reference<Enchantment>> found = Codex.byId(player.level(), id);
		if (found.isEmpty()) {
			return;
		}
		player.setAttached(Codex.GIFT_TAKEN, true);
		if (Codex.learned(player, found.get()) == 0) {
			Codex.setLearned(player, found.get(), 1);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
		message(player, Component.translatable("enchanter.genesis_hearts.learned", found.get().value().description()));
	}

	/** A plain book and some points: a random basic enchantment you don't know yet. */
	public void research(ServerPlayer player) {
		ItemStack book = item();
		if (!book.is(Items.BOOK)) {
			return;
		}
		List<Holder<Enchantment>> unknown = new ArrayList<>();
		for (String id : Codex.BASICS) {
			Codex.byId(player.level(), id).filter(e -> Codex.learned(player, e) == 0).ifPresent(unknown::add);
		}
		int cost = Codex.researchCost(player);
		if (unknown.isEmpty() || Codex.points(player) < cost) {
			return;
		}
		Holder<Enchantment> result = unknown.get(player.getRandom().nextInt(unknown.size()));
		Codex.addPoints(player, -cost);
		player.setAttached(Codex.RESEARCHED, Codex.researched(player) + 1);
		Codex.setLearned(player, result, 1);
		book.shrink(1);
		this.table.setChanged();
		player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
		player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
		message(player, Component.translatable("enchanter.genesis_hearts.researched", result.value().description()));
	}

	/** Spends points on the next level of an enchantment already in the Codex. */
	public void upgrade(ServerPlayer player, String id) {
		Optional<Holder.Reference<Enchantment>> found = Codex.byId(player.level(), id);
		if (found.isEmpty()) {
			return;
		}
		Holder<Enchantment> enchantment = found.get();
		int learned = Codex.learned(player, enchantment);
		int max = enchantment.value().getMaxLevel();
		if (learned < 1 || learned >= max) {
			return;
		}
		int cost = Codex.cost(max, learned + 1);
		if (Codex.points(player) < cost) {
			return;
		}
		Codex.addPoints(player, -cost);
		Codex.setLearned(player, enchantment, learned + 1);
		player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.2F);
	}

	/**
	 * Puts exactly the chosen enchantments on the item (free). Each level must be learned, or already be on the item;
	 * the library must be big enough for the level (see {@link Codex#maxLevelFor}); chosen enchantments must go together. Curses stay.
	 */
	public void apply(ServerPlayer player, Map<String, Integer> chosen) {
		ItemStack stack = item();
		if (stack.isEmpty() || stack.is(Items.ENCHANTED_BOOK)) {
			return;
		}
		ItemEnchantments current = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		List<Holder<Enchantment>> picked = new ArrayList<>();
		ItemEnchantments.Mutable result = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (Holder<Enchantment> existing : current.keySet()) {
			if (Codex.isCurse(existing)) {
				result.set(existing, current.getLevel(existing));
			}
		}
		for (Map.Entry<String, Integer> entry : chosen.entrySet()) {
			Optional<Holder.Reference<Enchantment>> found = Codex.byId(player.level(), entry.getKey());
			if (found.isEmpty()) {
				return;
			}
			Holder<Enchantment> enchantment = found.get();
			int level = entry.getValue();
			int had = current.getLevel(enchantment);
			boolean keeping = level == had;
			if (Codex.isCurse(enchantment) || !enchantment.value().isSupportedItem(stack) || level < 1
				|| level > enchantment.value().getMaxLevel()) {
				return;
			}
			if (!keeping && (level > Codex.learned(player, enchantment) || level > Codex.maxLevelFor(shelves()))) {
				return;
			}
			for (Holder<Enchantment> other : picked) {
				if (!Enchantment.areCompatible(enchantment, other)) {
					return;
				}
			}
			picked.add(enchantment);
			result.set(enchantment, level);
		}
		EnchantmentHelper.setEnchantments(stack, result.toImmutable());
		this.table.setChanged();
		// Same stat and advancement trigger as the vanilla table: Genesis unlocks the Arcane age (and the Nether) from it.
		if (!picked.isEmpty()) {
			player.awardStat(Stats.ENCHANT_ITEM);
			CriteriaTriggers.ENCHANTED_ITEM.trigger(player, stack, picked.size());
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
	}

	/** A bright chime and an orb pickup: points went in. */
	private static void pointsSound(ServerPlayer player) {
		player.level().playSound(null, player.blockPosition(), GenesisHearts.CRYSTAL_CHIME, SoundSource.PLAYERS, 0.8F, 1.5F);
		player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.0F);
	}

	private static void message(ServerPlayer player, Component text) {
		player.sendSystemMessage(text, true);
	}

	// ---- container plumbing --------------------------------------------------------------------------------------

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		if (index <= TURN_IN_SLOT) {
			if (!this.moveItemStackTo(stack, 2, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (Codex.turnInValue(stack) > 0) {
			if (!this.moveItemStackTo(stack, TURN_IN_SLOT, TURN_IN_SLOT + 1, false)) {
				return ItemStack.EMPTY;
			}
		} else if (this.slots.get(ITEM_SLOT).mayPlace(stack) && !this.slots.get(ITEM_SLOT).hasItem()) {
			this.slots.get(ITEM_SLOT).setByPlayer(stack.split(1));
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY, copy);
		} else {
			slot.setChanged();
		}
		return ItemStack.EMPTY;
	}



	@Override
	public void removed(Player player) {
		super.removed(player);
		this.access.execute((level, pos) -> this.clearContainer(player, this.table));
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(this.access, player, Blocks.ENCHANTING_TABLE);
	}
}
