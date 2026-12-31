package net.minecraft.world.entity;
public class Mob extends LivingEntity { public boolean finalizado; public Mob(String n,double x,double y,double z){super(n,x,y,z);}
 public SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor l,net.minecraft.world.DifficultyInstance d,EntitySpawnReason r,SpawnGroupData g){ finalizado=true; return g; } }
