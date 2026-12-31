package net.minecraft.world.entity;
public class EntityType<T> { public String n; java.util.function.Supplier<T> novo; public EntityType(String n){this.n=n;} public EntityType(String n,java.util.function.Supplier<T> s){this.n=n;novo=s;}
 public T create(net.minecraft.world.level.Level l,EntitySpawnReason r){ return novo.get(); }
 public static net.minecraft.resources.Identifier getKey(EntityType<?> t){return new net.minecraft.resources.Identifier(t.n);} }
