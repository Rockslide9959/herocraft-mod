package com.projecthero.mod.server;

/** v0.18.2 (user) server tools: per-dimension world borders ({@link HeroBorders}) and dimension locks ({@link DimensionLocks}). */
public final class ServerRules {
	private ServerRules() {
	}

	public static void initialize() {
		HeroBorders.initialize();
		DimensionLocks.initialize();
		ServerRulesCommands.initialize();
	}

	/** Static scratch only (the rules themselves are world data). */
	public static void clearSessionState() {
		HeroBorders.clearSessionState();
		DimensionLocks.clearSessionState();
	}
}
