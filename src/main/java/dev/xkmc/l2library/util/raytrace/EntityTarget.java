package dev.xkmc.l2library.util.raytrace;

import dev.xkmc.l2library.util.Proxy;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayList;

public class EntityTarget {

	public static final ArrayList<EntityTarget> LIST = new ArrayList<>();

	public final double max_distance, max_angle;
	public final int max_time;
	public int time;
	public Entity target;

	public EntityTarget(double max_distance, double max_angle, int max_time) {
		this.max_distance = max_distance;
		this.max_angle = max_angle;
		this.max_time = max_time;

		LIST.add(this);
	}

	public void updateTarget(@Nullable Entity entity) {
		if (target != entity) {
			onChange(entity);
		}
		target = entity;
		time = 0;
	}

	public void onChange(@Nullable Entity entity) {

	}

	@OnlyIn(Dist.CLIENT)
	public void tickRender() {
		if (target == null) {
			return;
		}
		Player player = Proxy.getClientPlayer();
		if (player == null) {
			updateTarget(null);
			return;
		}
		ItemStack stack = player.getMainHandItem();
		int distance = 0;
		if (stack.getItem() instanceof IGlowingTarget glow) {
			distance = glow.getDistance(stack);
		}
		if (distance == 0) {
			updateTarget(null);
			return;
		}

		Vec3 pos_a = player.getEyePosition();
		Vec3 vec = player.getViewVector(1);
		double len_v = vec.length();
		if (len_v < 1e-6) return;
		Vec3 dir = vec.scale(1.0 / len_v);
		// 判定分两级：
		//
		// 1. 准星射线与碰撞箱相交 → 一定算指向它。这是与身高无关的判据，
		//    指头、指脚、指中间都成立，不会像「判定点到中心的距离」那样
		//    在大体型上出现头部/脚部超出范围的问题。
		// 2. 不相交时退回原来的角度 + 垂距容差，允许稍微偏离仍保持高亮。
		//    这一步用碰撞箱中心而不是实体原点（脚底），否则巨型实体脚底离视线
		//    太远，指上半身会直接超阈值被清掉。
		Vec3 rayEnd = pos_a.add(dir.scale(distance));
		AABB box = target.getBoundingBox().inflate(target.getPickRadius());
		if (box.clip(pos_a, rayEnd).isEmpty()) {
			Vec3 toCenter = box.getCenter().subtract(pos_a);
			double len_d = toCenter.length();
			double angle = Math.acos(Math.max(-1.0, Math.min(1.0, toCenter.dot(dir) / Math.max(1e-6, len_d))));
			double dist = Math.sin(angle) * len_d;
			if (angle > max_angle && dist > max_distance) {
				updateTarget(null);
				return;
			}
		}
		time++;
		if (time >= max_time) {
			updateTarget(null);
		}
	}
}
