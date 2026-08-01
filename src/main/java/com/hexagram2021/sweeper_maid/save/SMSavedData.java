package com.hexagram2021.sweeper_maid.save;

import com.google.common.collect.Lists;
import com.hexagram2021.sweeper_maid.config.SMCommonConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 清洁女仆模组存档数据类喵~
 * <p>
 * 负责管理垃圾箱数据，包括：
 * <ul>
 *     <li>存储清理后的物品到多个垃圾箱容器中喵~</li>
 *     <li>NBT 数据序列化和反序列化喵~</li>
 *     <li>垃圾箱初始化和动态调整喵~</li>
 *     <li>线程安全的垃圾箱访问喵~</li>
 * </ul>
 * </p>
 *
 * @author liudongyu
 */
public final class SMSavedData extends SavedData {
	@SuppressWarnings("java:S3008")
	@Nullable
	private static SMSavedData INSTANCE;
	/**
	 * 存档数据名称喵~
	 */
	public static final String SAVED_DATA_NAME = "SweeperMaid-SavedData";
	/**
	 * 单个容器的最大物品槽位数喵~
	 */
	private static final int MAX_CONTAINER_SIZE = 54;

	/**
	 * 垃圾箱容器列表喵~
	 * <p>
	 * <b>FIFO 策略喵~</b> 新存入的物品优先进低 index 的垃圾箱（index 0 最新）；
	 * 当所有垃圾箱都装不下时，从最高 index 的垃圾箱开始清空腾出空间
	 * （最高 index 存的是最早进入垃圾箱的物品，作为"最旧的"被丢弃）。
	 * 这样物品在垃圾箱间按"低 index = 新，高 index = 旧"分布。
	 * </p>
	 */
	public final List<SimpleContainer> dustbins = Lists.newArrayList();

	/**
	 * 默认构造方法喵~
	 */
	public SMSavedData() {
		super();
	}

	/**
	 * NBT 数据标签 - 物品列表喵~
	 */
	private static final String TAG_ITEMS = "Items";
	/**
	 * NBT 数据标签 - 垃圾箱列表喵~
	 */
	private static final String TAG_DUSTBINS = "Dustbins";

	/**
	 * 从 NBT 数据加载存档数据喵~
	 *
	 * @param nbt NBT 标签喵~
	 */
	public SMSavedData(CompoundTag nbt) {
		this();
		if (nbt.contains(TAG_DUSTBINS, Tag.TAG_LIST)) {
			ListTag dustbinList = nbt.getList(TAG_DUSTBINS, Tag.TAG_COMPOUND);
			synchronized (this.dustbins) {
				this.dustbins.clear();
				for (int i = 0; i < dustbinList.size(); ++i) {
					CompoundTag dustbinTag = dustbinList.getCompound(i);
					SimpleContainer dustbin = createNewDustbin();
					dustbin.fromTag(dustbinTag.getList(TAG_ITEMS, Tag.TAG_COMPOUND));
					this.dustbins.add(dustbin);
				}
			}
		}
	}

	/**
	 * 将存档数据保存到 NBT 标签喵~
	 *
	 * @param nbt NBT 标签喵~
	 * @return 保存后的 NBT 标签喵~
	 */
	@Override
	public CompoundTag save(CompoundTag nbt) {
		synchronized (this.dustbins) {
			ListTag dustbinList = new ListTag();
			for (SimpleContainer dustbin : this.dustbins) {
				CompoundTag dustbinTag = new CompoundTag();
				dustbinTag.put(TAG_ITEMS, dustbin.createTag());
				dustbinList.add(dustbinTag);
			}
			nbt.put(TAG_DUSTBINS, dustbinList);
		}
		return nbt;
	}

	/**
	 * 获取存档数据实例喵~
	 *
	 * @return 存档数据实例喵~
	 * @throws NullPointerException 如果实例尚未初始化喵~
	 */
	public static SMSavedData getInstance() {
		return Objects.requireNonNull(INSTANCE, "SMSavedData has not been initialized yet!");
	}

	/**
	 * 设置存档数据实例喵~
	 *
	 * @param in 存档数据实例喵~
	 */
	public static void setInstance(SMSavedData in) {
		INSTANCE = in;
	}

	/**
	 * 添加物品到垃圾箱喵~
	 * <p>
	 * <b>FIFO 反向索引策略喵~</b>
	 * </p>
	 * <ol>
	 *     <li>从低 index（0）开始尝试存入 —— 新物品进入低 index 垃圾箱；</li>
	 *     <li>若新物品可放入任意一个垃圾箱（{@link SimpleContainer#canAddItem} 仅判定能否并入，
	 *         不返回剩余），则按低 → 高顺序找第一个能放的并放入；</li>
	 *     <li>若全部都放不下，则说明所有垃圾箱都满了，需为"新物品"腾位：
	 *         从 <b>最高 index</b>（存的是最旧物品）开始逐一清空该垃圾箱内容，
	 *         每清空一个就重试 {@code canAddItem}，直到能放入为止或所有 bin 都被清空。
	 *         被彻底删除的就是"先存入的物品"。</li>
	 * </ol>
	 * <p>
	 * 注意：此处不合并跨垃圾箱堆叠 —— 我们尽量复用 {@link SimpleContainer#addItem} 的合并能力
	 * 让同一垃圾箱内同物堆叠以节省槽位。
	 * </p>
	 *
	 * @param stack 要添加的物品堆喵~
	 */
	public void addItemToDustbin(ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		synchronized (this.dustbins) {
			if (this.dustbins.isEmpty()) {
				return;
			}
			// Try to place into the first (lowest index) dustbin that can accept the stack.
			for (SimpleContainer dustbin : this.dustbins) {
				if (dustbin.canAddItem(stack)) {
					dustbin.addItem(stack);
					return;
				}
			}
			// All dustbins full: make room by discarding oldest items (highest index first).
			// Clear dustbins from highest index down until the stack fits, then put it in
			// the first (lowest index) dustbin — newly added items go to low indices.
			for (int i = this.dustbins.size() - 1; i >= 0; --i) {
				SimpleContainer victim = this.dustbins.get(i);
				victim.clearContent();
				// Re-check: a lower-index dustbin may now still be unable to add because
				// we only cleared a high-index one. But canAddItem depends only on each
				// dustbin's own slots. The first (index 0) dustbin is full and was not cleared.
				// So we need to try placing again after each clear; put into the lowest-index
				// dustbin that now has space — which will be a cleared one once we reach it.
				// However, to honor "new items -> low index", we attempt insertion into
				// the lowest-index dustbin that has space (typically the one at index 0
				// won't have space unless it was already empty). Simplest correct behavior:
				// after clearing some bins, the first (lowest index) one that canAddItem is
				// where we put it. Since we clear from high to low, eventually the bin at
				// index 0 may itself be cleared if all others insufficient.
				for (SimpleContainer dustbin : this.dustbins) {
					if (dustbin.canAddItem(stack)) {
						dustbin.addItem(stack);
						return;
					}
				}
			}
		// If we reach here, even clearing everything could not fit (e.g., stack larger
		// than a single empty dustbin's capacity). Fall back: put into the first dustbin
		// and let addItem return the remainder (which is dropped).
		this.dustbins.get(0).addItem(stack);
	}

	/**
	 * 清空指定索引的垃圾箱喵~
	 * <p>
	 * 在 {@code synchronized(this.dustbins)} 保护下调用 {@link SimpleContainer#clearContent()}，
	 * 并标记存档为脏以便落盘。
	 * </p>
	 *
	 * @param index 垃圾箱索引喵~
	 * @return 实际被清空的物品槽数喵~ 若索引越界返回 0
	 */
	public int clearDustbin(int index) {
		synchronized (this.dustbins) {
			if (index < 0 || index >= this.dustbins.size()) {
				return 0;
			}
			SimpleContainer dustbin = this.dustbins.get(index);
			int cleared = 0;
			for (int i = 0; i < dustbin.getContainerSize(); ++i) {
				if (!dustbin.getItem(i).isEmpty()) {
					cleared += 1;
				}
			}
			dustbin.clearContent();
			this.setDirty();
			return cleared;
		}
	}

	/**
	 * 清空所有垃圾箱喵~
	 * <p>
	 * 在 {@code synchronized(this.dustbins)} 保护下逐个调用 {@link SimpleContainer#clearContent()}，
	 * 并标记存档为脏以便落盘。
	 * </p>
	 *
	 * @return 被清空的垃圾箱数量喵~
	 */
	public int clearAllDustbins() {
		synchronized (this.dustbins) {
			int cleared = 0;
			for (SimpleContainer dustbin : this.dustbins) {
				dustbin.clearContent();
				cleared += 1;
			}
			this.setDirty();
			return cleared;
		}
	}
	}

	/**
	 * 获取指定索引的垃圾箱容器喵~
	 *
	 * @param index 垃圾箱索引喵~
	 * @return 垃圾箱容器喵~
	 */
	public static SimpleContainer getDustbinContainer(int index) {
		return getInstance().dustbins.get(index);
	}

	/**
	 * 访问垃圾箱列表喵~
	 * <p>
	 * 以线程安全的方式访问垃圾箱列表，并标记数据为已修改喵~
	 * </p>
	 *
	 * @param consumer 访问垃圾箱列表的消费者函数喵~
	 */
	public void accessDustbins(Consumer<List<SimpleContainer>> consumer) {
		synchronized (this.dustbins) {
			consumer.accept(this.dustbins);
		}
		this.setDirty();
	}

	/**
	 * 初始化垃圾箱列表喵~
	 * <p>
	 * 根据配置调整垃圾箱数量，确保与配置一致喵~
	 * </p>
	 */
	public static void initialize() {
		List<SimpleContainer> dustbins = getInstance().dustbins;

		// Initialize dustbins.
		synchronized (dustbins) {
			int expectedSize = SMCommonConfig.DUSTBIN_COUNT.get();
			if (dustbins.size() == expectedSize) {
				return;
			}
			if (dustbins.size() < expectedSize) {
				for (int i = dustbins.size(); i < expectedSize; ++i) {
					dustbins.add(createNewDustbin());
				}
			} else {
				do {
					dustbins.remove(dustbins.size() - 1);
				} while (dustbins.size() > expectedSize);
			}
		}
	}

	/**
	 * 创建新的垃圾箱容器喵~
	 * <p>
	 * 创建一个具有最大槽位数的简单容器，并在内容变化时标记存档数据为已修改喵~
	 * </p>
	 *
	 * @return 新的垃圾箱容器喵~
	 */
	private static SimpleContainer createNewDustbin() {
		return new SimpleContainer(MAX_CONTAINER_SIZE) {
			@Override
			public void setChanged() {
				super.setChanged();
				if (INSTANCE != null) {
					INSTANCE.setDirty();
				}
			}
		};
	}
}
