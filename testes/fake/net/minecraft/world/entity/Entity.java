package net.minecraft.world.entity;
public class Entity { public enum RemovalReason { KILLED, DISCARDED, UNLOADED_TO_CHUNK }
 EntityType<?> t; double x,y,z; java.util.UUID u=java.util.UUID.randomUUID(); public int tickCount; public java.util.Set<String> marcas=new java.util.HashSet<>(); RemovalReason saida;
 public Entity(String n,double x,double y,double z){t=new EntityType<>(n);this.x=x;this.y=y;this.z=z;} public EntityType<?> getType(){return t;} public double getX(){return x;} public double getY(){return y;} public double getZ(){return z;} public java.util.UUID getUUID(){return u;}
 public void snapTo(double x,double y,double z){this.x=x;this.y=y;this.z=z;} public boolean addTag(String s){return marcas.add(s);} public void discard(){ if(saida==null) saida=RemovalReason.DISCARDED; }
 public java.util.List<Entity> getPassengers(){return java.util.List.of();} public Entity getVehicle(){return null;} public boolean isRemoved(){return saida!=null;} public RemovalReason getRemovalReason(){return saida;} public boolean isAlive(){return saida==null;} }
