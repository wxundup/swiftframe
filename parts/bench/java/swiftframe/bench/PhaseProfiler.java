package swiftframe.bench;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.metrics.MetricCategory;
import org.lwjgl.opengl.GL33C;

/** Sums CPU time, and optionally GPU time, for each of the game's own profiler sections. */
public final class PhaseProfiler implements ProfilerFiller {
	static final class Node {
		final String name;
		final Node parent;
		final int depth;
		final Map<String, Node> children = new HashMap<>();
		long cpu, gpu, calls, start;
		int gpuStart = -1;

		Node(String name, Node parent) {
			this.name = name;
			this.parent = parent;
			this.depth = parent == null ? 0 : parent.depth + 1;
		}
	}

	private static final int GPU_DEPTH = 9;
	private static final int FRAMES = 8;

	private static final class GpuFrame {
		int[] ids = new int[1024];
		int allocated, used;
		final List<Node> nodes = new ArrayList<>();
		final List<int[]> spans = new ArrayList<>();
	}

	final Node root = new Node("frame", null);
	private Node cur = this.root;
	private boolean gpu;
	private final GpuFrame[] ring = new GpuFrame[FRAMES];
	private int frame;
	public long frames;
	public long gpuFrames;

	PhaseProfiler(boolean gpu) {
		this.gpu = gpu;
		for (int i = 0; i < FRAMES; i++) {
			this.ring[i] = new GpuFrame();
		}
	}

	private int stamp() {
		GpuFrame f = this.ring[this.frame % FRAMES];
		if (f.used == f.ids.length) {
			return -1;
		}
		if (f.used == f.allocated) {
			f.ids[f.allocated++] = GL33C.glGenQueries();
		}
		GL33C.glQueryCounter(f.ids[f.used], GL33C.GL_TIMESTAMP);
		return f.used++;
	}

	private void open(Node n) {
		this.cur = n;
		if (this.gpu && n.depth <= GPU_DEPTH) {
			n.gpuStart = this.stamp();
		}
		n.start = System.nanoTime();
	}

	private void close(Node n) {
		n.cpu += System.nanoTime() - n.start;
		n.calls++;
		if (this.gpu && n.gpuStart >= 0) {
			int end = this.stamp();
			if (end >= 0) {
				GpuFrame f = this.ring[this.frame % FRAMES];
				f.nodes.add(n);
				f.spans.add(new int[] {n.gpuStart, end});
			}
			n.gpuStart = -1;
		}
		this.cur = n.parent;
	}

	@Override
	public void startTick() {
	}

	/** Called once at the top of each frame. */
	void frame() {
		while (this.cur != this.root) {
			this.close(this.cur);
		}
		if (this.frames++ > 0) {
			this.close(this.root);
		}
		this.frame++;
		GpuFrame f = this.ring[this.frame % FRAMES];
		if (f.used > 0) {
			long[] t = new long[f.used];
			for (int i = 0; i < f.used; i++) {
				t[i] = GL33C.glGetQueryObjectui64(f.ids[i], GL33C.GL_QUERY_RESULT);
			}
			for (int i = 0; i < f.nodes.size(); i++) {
				int[] s = f.spans.get(i);
				f.nodes.get(i).gpu += t[s[1]] - t[s[0]];
			}
			this.gpuFrames++;
			f.nodes.clear();
			f.spans.clear();
			f.used = 0;
		}
		this.open(this.root);
	}

	void free() {
		// The profiler of the current frame stays in use until that frame ends.
		this.gpu = false;
		for (GpuFrame f : this.ring) {
			for (int i = 0; i < f.allocated; i++) {
				GL33C.glDeleteQueries(f.ids[i]);
			}
		}
	}

	@Override
	public void endTick() {
	}

	@Override
	public void push(String name) {
		Node n = this.cur.children.get(name);
		if (n == null) {
			n = new Node(name, this.cur);
			this.cur.children.put(name, n);
		}
		this.open(n);
	}

	@Override
	public void push(Supplier<String> name) {
		this.push(name.get());
	}

	@Override
	public void pop() {
		if (this.cur != this.root) {
			this.close(this.cur);
		}
	}

	@Override
	public void popPush(String name) {
		this.pop();
		this.push(name);
	}

	@Override
	public void popPush(Supplier<String> name) {
		this.popPush(name.get());
	}

	@Override
	public void markForCharting(MetricCategory category) {
	}

	@Override
	public void incrementCounter(String name, int amount) {
	}

	@Override
	public void incrementCounter(Supplier<String> name, int amount) {
	}

	String report() {
		StringBuilder b = new StringBuilder(String.format("%-52s %9s %9s %9s %7s%n", "phase", "cpu us", "self us", "gpu us", "calls"));
		this.print(b, this.root);
		return b.toString();
	}

	private void print(StringBuilder b, Node n) {
		double f = Math.max(1, this.frames - 1);
		double cpu = n.cpu / f / 1000.0;
		double gpuUs = n.gpu / (double) Math.max(1, this.gpuFrames) / 1000.0;
		if (n.depth > 0 && cpu < 0.3 && gpuUs < 0.5) {
			return;
		}
		long inner = 0;
		for (Node c : n.children.values()) {
			inner += c.cpu;
		}
		b.append(String.format("%-52s %9.2f %9.2f %9.2f %7.2f%n", "  ".repeat(n.depth) + n.name, cpu, (n.cpu - inner) / f / 1000.0, gpuUs, n.calls / f));
		n.children.values().stream().sorted((x, y) -> Long.compare(y.cpu, x.cpu)).forEach(c -> this.print(b, c));
	}
}
