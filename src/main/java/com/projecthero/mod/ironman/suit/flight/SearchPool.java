package com.projecthero.mod.ironman.suit.flight;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * v0.18.11 suit flight: the threads the way-finding runs on, so a long search never holds up a server tick. Two at most, low priority,
 * gone after ten idle seconds. A task only holds block copies and numbers ({@link WorldSnapshot}), never a world, so one that is still
 * running when a server stops keeps nothing alive.
 */
final class SearchPool {
	private static final ThreadPoolExecutor POOL = new ThreadPoolExecutor(2, 2, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
		Thread t = new Thread(r, "Project Hero suit flight");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY + 1);
		return t;
	});
	static {
		POOL.allowCoreThreadTimeOut(true);
	}

	private SearchPool() {
	}

	static CompletableFuture<PathSearch.Result> submit(FlightGrid grid, PathSearch.Request rq) {
		return CompletableFuture.supplyAsync(() -> PathSearch.run(grid, rq), POOL);
	}
}
