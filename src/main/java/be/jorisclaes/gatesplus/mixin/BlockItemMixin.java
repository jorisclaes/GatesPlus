package be.jorisclaes.gatesplus.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import be.jorisclaes.gatesplus.protection.Protection;

/** A hole in a gate that is filled by hand counts right away, not only at the next periodic check. */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
	@Inject(method = "placeBlock", at = @At("RETURN"))
	private void gatesplus$checkGate(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && context.getLevel() instanceof ServerLevel level) {
			Protection.onBlockPlaced(level, context.getClickedPos());
		}
	}
}
