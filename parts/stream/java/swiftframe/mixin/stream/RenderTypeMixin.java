package swiftframe.mixin.stream;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import swiftframe.Opt;
import swiftframe.frame.VertexStream;

@Mixin(RenderType.class)
abstract class RenderTypeMixin {
	@WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexFormat;uploadImmediateVertexBuffer(Ljava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;"))
	private GpuBuffer swiftframe$vertices(VertexFormat format, ByteBuffer data, Operation<GpuBuffer> original, @Share("vertex") LocalIntRef vertex) {
		int at = Opt.STREAM_VERTICES.on ? VertexStream.write(data, format.getVertexSize()) : -1;
		vertex.set(Math.max(at, 0));
		return at < 0 ? original.call(format, data) : VertexStream.buffer();
	}

	@WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexFormat;uploadImmediateIndexBuffer(Ljava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;"))
	private GpuBuffer swiftframe$indices(VertexFormat format, ByteBuffer data, Operation<GpuBuffer> original, @Share("index") LocalIntRef index, @Local(argsOnly = true) MeshData mesh) {
		int at = Opt.STREAM_VERTICES.on ? VertexStream.write(data, mesh.drawState().indexType().bytes) : -1;
		index.set(Math.max(at, 0));
		return at < 0 ? original.call(format, data) : VertexStream.buffer();
	}

	@WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIII)V"))
	private void swiftframe$draw(RenderPass pass, int baseVertex, int firstIndex, int count, int instances, Operation<Void> original, @Share("vertex") LocalIntRef vertex, @Share("index") LocalIntRef index) {
		original.call(pass, baseVertex + vertex.get(), firstIndex + index.get(), count, instances);
	}
}
