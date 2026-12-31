package net.minecraft.world.level.gamerules;
public class GameRules { public static final GameRule<Boolean> MOB_GRIEFING=new GameRule<>(); public static final GameRule<Integer> RANDOM_TICK_SPEED=new GameRule<>(); public int randomTick=3;
 @SuppressWarnings("unchecked") public <T> T get(GameRule<T> r){ return r==RANDOM_TICK_SPEED?(T)Integer.valueOf(randomTick):(T)Boolean.TRUE; }
 public <T> void set(GameRule<T> r,T v,net.minecraft.server.MinecraftServer s){ if(r==RANDOM_TICK_SPEED) randomTick=(Integer)v; } }
