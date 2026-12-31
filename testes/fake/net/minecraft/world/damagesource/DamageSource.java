package net.minecraft.world.damagesource;
public class DamageSource { String m; net.minecraft.world.entity.Entity q; public DamageSource(String m){this.m=m;} public DamageSource(String m,net.minecraft.world.entity.Entity q){this.m=m;this.q=q;}
 public net.minecraft.world.entity.Entity getEntity(){return q;} public net.minecraft.world.entity.Entity getDirectEntity(){return q;} public String getMsgId(){return m;} }
