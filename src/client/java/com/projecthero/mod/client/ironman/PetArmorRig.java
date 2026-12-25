package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.mixin.AgeableListModelAccessor;
import com.projecthero.mod.client.mixin.LlamaModelAccessor;
import com.projecthero.mod.ironman.entity.PetBody;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** v0.18.11 which parts of a vanilla animal's model the armour's bones are: each a chain from the model's top down. */
final class PetArmorRig {
	private final ModelPart[] head, body, tail;
	/** Right front, left front, right hind, left hind (a parrot's wings and an allay's arms are its front ones). */
	private final ModelPart[][] legs;

	private PetArmorRig(ModelPart[] head, ModelPart[] body, ModelPart[] tail, ModelPart[]... legs) {
		this.head = head;
		this.body = body;
		this.tail = tail;
		this.legs = legs;
	}

	private static ModelPart[] c(ModelPart... chain) {
		return chain;
	}

	private static List<ModelPart> list(Iterable<ModelPart> parts) {
		List<ModelPart> l = new ArrayList<>();
		parts.forEach(l::add);
		return l;
	}

	static PetArmorRig of(PetBody kind, EntityModel<?> model) {
		switch (kind) {
			case CAT -> {
				List<ModelPart> b = list(((AgeableListModelAccessor) model).projecthero$bodyParts()); // body, left hind, right hind, left front, right front, tail, its end
				return new PetArmorRig(c(list(((AgeableListModelAccessor) model).projecthero$headParts()).get(0)), c(b.get(0)), c(b.get(5)), c(b.get(4)), c(b.get(3)), c(b.get(2)), c(b.get(1)));
			}
			case HORSE, FOX -> {
				List<ModelPart> b = list(((AgeableListModelAccessor) model).projecthero$bodyParts()); // body, right hind, left hind, right front, left front
				ModelPart body = b.get(0);
				return new PetArmorRig(c(list(((AgeableListModelAccessor) model).projecthero$headParts()).get(0)), c(body), c(body, body.getChild("tail")), c(b.get(3)), c(b.get(4)), c(b.get(1)), c(b.get(2)));
			}
			case AXOLOTL -> {
				ModelPart body = list(((AgeableListModelAccessor) model).projecthero$bodyParts()).get(0);
				return new PetArmorRig(c(body, body.getChild("head")), c(body), c(body, body.getChild("tail")), c(body, body.getChild("right_front_leg")),
						c(body, body.getChild("left_front_leg")), c(body, body.getChild("right_hind_leg")), c(body, body.getChild("left_hind_leg")));
			}
			case LLAMA -> {
				LlamaModelAccessor m = (LlamaModelAccessor) model;
				ModelPart[] body = c(m.projecthero$body());
				return new PetArmorRig(c(m.projecthero$head()), body, body, c(m.projecthero$rightFrontLeg()), c(m.projecthero$leftFrontLeg()), c(m.projecthero$rightHindLeg()),
						c(m.projecthero$leftHindLeg()));
			}
			case CAMEL -> {
				ModelPart root = ((HierarchicalModel<?>) model).root(), body = root.getChild("body");
				return new PetArmorRig(c(root, body, body.getChild("head")), c(root, body), c(root, body, body.getChild("tail")), c(root, root.getChild("right_front_leg")),
						c(root, root.getChild("left_front_leg")), c(root, root.getChild("right_hind_leg")), c(root, root.getChild("left_hind_leg")));
			}
			case PARROT -> {
				ModelPart root = ((HierarchicalModel<?>) model).root();
				return new PetArmorRig(c(root, root.getChild("head")), c(root, root.getChild("body")), c(root, root.getChild("tail")), c(root, root.getChild("right_wing")),
						c(root, root.getChild("left_wing")), c(root, root.getChild("right_leg")), c(root, root.getChild("left_leg")));
			}
			case ALLAY -> {
				ModelPart root = ((HierarchicalModel<?>) model).root(), body = root.getChild("body"); // no legs: what would be on them is on the end of its body
				ModelPart[] low = c(root, body);
				return new PetArmorRig(c(root, root.getChild("head")), low, low, c(root, body, body.getChild("right_arm")), c(root, body, body.getChild("left_arm")), low, low);
			}
			default -> throw new IllegalArgumentException(kind + " has a layer of its own");
		}
	}

	ModelPart[] chain(WolfArmorPlates.Bone bone, int limb) {
		return switch (bone) {
			case HEAD -> head;
			case TAIL -> tail;
			case LEG -> legs[limb & 3];
			default -> body;
		};
	}
}
