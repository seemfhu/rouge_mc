"""Server mocks for movement and vanilla respawn. Not packaged."""
extend('Entity','''private final java.util.UUID testId=java.util.UUID.randomUUID();
public java.util.UUID m_20148_(){return testId;}
public Vec3 m_20184_(){return new Vec3();}''')
extend('PlayerEvent','public static class PlayerRespawnEvent extends PlayerEvent{}')

