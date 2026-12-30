package framelift.present;

import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.Library;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.FFIType;
import org.lwjgl.system.libffi.LibFFI;

/** Calls Windows functions and COM methods through the libffi that comes with LWJGL, so any Java version works. */
final class Com {
	private static final Map<String, FFICIF> CIFS = new ConcurrentHashMap<>();

	private Com() {
	}

	/** A native function. The signature is the result followed by the arguments: i = 32 bit, p = 64 bit, v = nothing. */
	static final class Fn {
		private final long address;
		private final FFICIF cif;
		private final int count;
		private final boolean narrow;

		Fn(long address, String signature) {
			if (address == 0) {
				throw new IllegalStateException("Missing native function");
			}
			this.address = address;
			this.count = signature.length() - 1;
			this.narrow = signature.charAt(0) == 'i';
			this.cif = CIFS.computeIfAbsent(signature, Fn::prepare);
		}

		/** Never freed, but there is only one for each of the few signatures. libffi keeps the pointer to the types. */
		private static FFICIF prepare(String signature) {
			int count = signature.length() - 1;
			FFICIF cif = FFICIF.malloc();
			PointerBuffer types = MemoryUtil.memAllocPointer(Math.max(1, count));
			for (int i = 0; i < count; i++) {
				types.put(i, type(signature.charAt(i + 1)));
			}
			types.limit(count);
			if (LibFFI.ffi_prep_cif(cif, LibFFI.FFI_DEFAULT_ABI, type(signature.charAt(0)), types) != LibFFI.FFI_OK) {
				throw new IllegalStateException("Bad native signature " + signature);
			}
			return cif;
		}

		private static FFIType type(char c) {
			return c == 'i' ? LibFFI.ffi_type_sint32 : c == 'p' ? LibFFI.ffi_type_sint64 : LibFFI.ffi_type_void;
		}

		long call(long... args) {
			if (args.length != this.count) {
				throw new IllegalArgumentException(args.length + " arguments instead of " + this.count);
			}
			try (MemoryStack stack = MemoryStack.stackPush()) {
				ByteBuffer result = stack.calloc(8, 8);
				PointerBuffer values = stack.mallocPointer(this.count);
				for (int i = 0; i < this.count; i++) {
					long slot = stack.nmalloc(8, 8);
					MemoryUtil.memPutLong(slot, args[i]);
					values.put(i, slot);
				}
				LibFFI.ffi_call(this.cif, this.address, result, values);
				return this.narrow ? result.getInt(0) : result.getLong(0);
			}
		}
	}

	static Fn method(long object, int index, String signature) {
		return new Fn(MemoryUtil.memGetAddress(MemoryUtil.memGetAddress(object) + 8L * index), signature);
	}

	static Fn function(String library, String name, String signature) {
		return new Fn(Library.loadNative(Com.class, "framelift", library).getFunctionAddress(name), signature);
	}

	static long guid(MemoryStack stack, String text) {
		String s = text.replace("-", "");
		long g = stack.nmalloc(8, 16);
		MemoryUtil.memPutInt(g, (int) Long.parseLong(s.substring(0, 8), 16));
		MemoryUtil.memPutShort(g + 4, (short) Integer.parseInt(s.substring(8, 12), 16));
		MemoryUtil.memPutShort(g + 6, (short) Integer.parseInt(s.substring(12, 16), 16));
		for (int i = 0; i < 8; i++) {
			MemoryUtil.memPutByte(g + 8 + i, (byte) Integer.parseInt(s.substring(16 + 2 * i, 18 + 2 * i), 16));
		}
		return g;
	}

	static void check(String what, long result) {
		if ((int) result < 0) {
			throw new IllegalStateException(what + " failed with 0x" + Integer.toHexString((int) result));
		}
	}

	static long query(MemoryStack stack, long object, String guid) {
		PointerBuffer out = stack.mallocPointer(1);
		check("QueryInterface", method(object, 0, "ippp").call(object, guid(stack, guid), out.address()));
		return out.get(0);
	}

	static void release(long object) {
		if (object != 0) {
			method(object, 2, "ip").call(object);
		}
	}
}
