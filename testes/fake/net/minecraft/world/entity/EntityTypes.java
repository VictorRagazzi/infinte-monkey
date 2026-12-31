package net.minecraft.world.entity;
import net.minecraft.world.entity.monster.*; import net.minecraft.world.entity.animal.golem.SnowGolem;
public class EntityTypes { public static final EntityType<Enderman> ENDERMAN = new EntityType<>("enderman", Enderman::new);
 public static final EntityType<Creeper> CREEPER = new EntityType<>("creeper", Creeper::new);
 public static final EntityType<SnowGolem> SNOW_GOLEM = new EntityType<>("snow_golem", ()->new SnowGolem(0,64,0));
 public static final EntityType<Mob> ZOMBIE = new EntityType<>("zombie", ()->new Mob("zombie",0,64,0)), SKELETON = new EntityType<>("skeleton", ()->new Mob("skeleton",0,64,0)), SPIDER = new EntityType<>("spider", ()->new Mob("spider",0,64,0)); }
