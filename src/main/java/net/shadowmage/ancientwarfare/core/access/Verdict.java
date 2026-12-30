package net.shadowmage.ancientwarfare.core.access;

public enum Verdict {
	ALLOW, DENY, UNKNOWN;

	public static Verdict of(boolean allowed) {
		return allowed ? ALLOW : DENY;
	}
}
