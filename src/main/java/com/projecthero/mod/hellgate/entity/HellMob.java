package com.projecthero.mod.hellgate.entity;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.syndicate.entity.SyndicateThug;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.7: base of the Hell Gate's people -- demons (and the demon brutes) and the damned. Player-model humans in detailed skins
 * (drawn by the Syndicate player-model renderer with their own {@link Skin} textures, so the Syndicate skin list stays untouched),
 * melee AI from the Syndicate thug. All of them are fire immune (the entity types say so) and the Gate's own traps spare them.
 */
public abstract class HellMob extends SyndicateThug {
	private static final EntityDataAccessor<Byte> DATA_HELL_SKIN = SynchedEntityData.defineId(HellMob.class, EntityDataSerializers.BYTE);

	/** The skins, {@code textures/entity/hellgate/<name>.png} (painted by {@code scratchpad/v0187/gen_hellgate_v0187.js}). */
	public enum Skin {
		DEMON_A("demon_a"), DEMON_B("demon_b"), BRUTE("demon_brute"), DAMNED_A("damned_a"), DAMNED_B("damned_b");

		private final ResourceLocation texture;

		Skin(String name) {
			this.texture = ProjectHeroMod.id("textures/entity/hellgate/" + name + ".png");
		}

		public ResourceLocation texture() {
			return texture;
		}
	}

	protected HellMob(EntityType<? extends HellMob> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_HELL_SKIN, (byte) defaultHellSkin().ordinal());
	}

	protected abstract Skin defaultHellSkin();

	/** Picks a skin variant and arms the mob (after the thug's own spawn set-up). */
	protected abstract void outfit();

	public Skin hellSkin() {
		int i = entityData.get(DATA_HELL_SKIN);
		Skin[] all = Skin.values();
		return i >= 0 && i < all.length ? all[i] : defaultHellSkin();
	}

	public void setHellSkin(Skin skin) {
		entityData.set(DATA_HELL_SKIN, (byte) skin.ordinal());
	}

	@Override
	protected SyndicateSkin defaultSkin() {
		return SyndicateSkin.THUG_A; // only decides the arm width (wide); the texture is the hell skin
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setSkin(SyndicateSkin.THUG_A);
		outfit();
		return out;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("HellSkin", entityData.get(DATA_HELL_SKIN));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("HellSkin")) {
			entityData.set(DATA_HELL_SKIN, tag.getByte("HellSkin"));
		}
	}
}
