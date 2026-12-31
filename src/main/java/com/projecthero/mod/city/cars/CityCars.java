package com.projecthero.mod.city.cars;

import java.util.function.BiConsumer;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;

/** v0.18.11: the City's cars: what is registered for them. */
public final class CityCars {
	public static final EntityType<CityCarEntity> CAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("city_car"),
			EntityType.Builder.<CityCarEntity>of(CityCarEntity::new, MobCategory.MISC).sized(2.2f, 1.85f).eyeHeight(1.2f).clientTrackingRange(8).updateInterval(2).fireImmune().build("city_car"));
	public static final SoundEvent HORN = sound("horn");
	public static final SoundEvent ENGINE = sound("engine");
	public static final ResourceKey<DamageType> HIT_BY_CAR = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("city_car"));

	/** Set by the client: tells the server that the car it drives has hit something. */
	public static BiConsumer<CityCarEntity, Float> clientBump = (c, v) -> {
	};

	/** Driver to server: the horn ({@code bump} 0), or it ran into something this fast. */
	public record Say(int car, float bump) implements CustomPacketPayload {
		public static final Type<Say> TYPE = new Type<>(ProjectHeroMod.id("city_car"));
		public static final StreamCodec<FriendlyByteBuf, Say> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.car);
			b.writeFloat(p.bump);
		}, b -> new Say(b.readVarInt(), b.readFloat()));

		@Override
		public Type<Say> type() {
			return TYPE;
		}
	}

	private CityCars() {
	}

	private static SoundEvent sound(String name) {
		var id = ProjectHeroMod.id("city.car." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(CAR, CityCarEntity.createAttributes());
		PayloadTypeRegistry.playC2S().register(Say.TYPE, Say.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Say.TYPE, (p, c) -> {
			if (c.player().getVehicle() instanceof CityCarEntity car && car.getId() == p.car() && car.getFirstPassenger() == c.player()) {
				if (p.bump() > 0) {
					car.bumped(c.player().serverLevel(), Math.min(1.2, p.bump()));
				} else {
					car.horn(c.player());
				}
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(level -> CarPark.get(level).tick(level));
	}

	/** A parked car, not in the world yet. */
	public static CityCarEntity create(Level level, BlockPos at, float yaw, CarKind kind, int paint) {
		CityCarEntity c = new CityCarEntity(CAR, level);
		c.look(kind, paint);
		c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
		c.yBodyRot = c.yHeadRot = yaw;
		c.parkedAt(at, yaw);
		return c;
	}
}
