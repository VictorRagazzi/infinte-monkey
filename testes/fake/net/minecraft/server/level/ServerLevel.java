package net.minecraft.server.level;
public class ServerLevel extends net.minecraft.world.level.Level implements net.minecraft.world.level.ServerLevelAccessor {
 public net.minecraft.world.DifficultyInstance getCurrentDifficultyAt(net.minecraft.core.BlockPos p){return new net.minecraft.world.DifficultyInstance();}
 public final net.minecraft.world.level.gamerules.GameRules regras=new net.minecraft.world.level.gamerules.GameRules(); public java.util.List<net.minecraft.world.entity.Entity> e=new java.util.ArrayList<>(); public Iterable<net.minecraft.world.entity.Entity> getAllEntities(){return e;}
 public java.util.Set<Long> forcados=new java.util.HashSet<>(); public boolean chovendo; public long hora=1000;
 public boolean setChunkForced(int x,int z,boolean f){ long k=((long)x<<32)|(z&0xffffffffL); return f?forcados.add(k):forcados.remove(k); }
 public boolean isPositionEntityTicking(net.minecraft.core.BlockPos p){return true;} public boolean isRaining(){return chovendo;} public long getOverworldClockTime(){return hora;}
 public net.minecraft.world.Difficulty getDifficulty(){return net.minecraft.world.Difficulty.NORMAL;} public net.minecraft.world.level.gamerules.GameRules getGameRules(){return regras;}
 public boolean addFreshEntity(net.minecraft.world.entity.Entity x){ return e.add(x); }
 public boolean removeBlock(net.minecraft.core.BlockPos p,boolean m){ por(p.x,p.y,p.z,"Block{minecraft:air}"); return true; }
 public <T> java.util.List<T> getEntitiesOfClass(Class<T> c,net.minecraft.world.phys.AABB a,java.util.function.Predicate<? super T> f){ return e.stream().filter(x->c.isInstance(x)&&!x.isRemoved()&&a.contains(x.getX(),x.getY(),x.getZ())).map(c::cast).filter(f).toList(); } }
