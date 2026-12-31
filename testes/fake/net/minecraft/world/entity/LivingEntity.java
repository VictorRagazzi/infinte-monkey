package net.minecraft.world.entity;
public class LivingEntity extends Entity { net.minecraft.world.damagesource.DamageSource dano; public LivingEntity(String n,double x,double y,double z){super(n,x,y,z);}
 public void morrer(String causa){ dano=new net.minecraft.world.damagesource.DamageSource(causa); }
 int semAcao; public void setNoActionTime(int n){semAcao=n;} public int getNoActionTime(){return semAcao;}
 public void morrer(String causa,Entity quem){ dano=new net.minecraft.world.damagesource.DamageSource(causa,quem); }
 public boolean isAlive(){return dano==null && super.isAlive();} public net.minecraft.world.damagesource.DamageSource getLastDamageSource(){return dano;} }
