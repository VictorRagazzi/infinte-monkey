package net.minecraft.world.level;
import net.minecraft.core.BlockPos; import net.minecraft.world.level.block.state.BlockState;
public abstract class Level { public static final net.minecraft.resources.ResourceKey<Level> OVERWORLD=new net.minecraft.resources.ResourceKey<>(), END=new net.minecraft.resources.ResourceKey<>();
 public net.minecraft.resources.ResourceKey<Level> d; public net.minecraft.resources.ResourceKey<Level> dimension(){return d;}
 public net.minecraft.world.level.chunk.LevelChunk getChunk(int x,int z){ return null; }
 public int getMinY(){return -64;} public int getMaxY(){return 319;}
 public java.util.Map<Long,BlockState> b=new java.util.HashMap<>();
 public static final BlockState AR=new BlockState("Block{minecraft:air}"), PEDRA=new BlockState("Block{minecraft:stone}");
 static long k(int x,int y,int z){ return ((x&0x3ffffffL)<<38)|((z&0x3ffffffL)<<12)|(y&0xfffL);} 
 public void por(int x,int y,int z,String s){ b.put(k(x,y,z),new BlockState(s)); }
 // o tempo de cada lugar: o teste troca estas duas regras
 public java.util.function.BiFunction<Integer,Integer,net.minecraft.world.level.biome.Biome.Precipitation> precipitacao=(x,z)->net.minecraft.world.level.biome.Biome.Precipitation.RAIN;
 public java.util.function.BiPredicate<Integer,Integer> derrete=(x,z)->false;
 public int getSeaLevel(){return 63;}
 public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getBiome(BlockPos p){ return ()->new net.minecraft.world.level.biome.Biome(precipitacao.apply(p.x,p.z)); }
 @SuppressWarnings("unchecked")
 public net.minecraft.world.attribute.EnvironmentAttributeSystem environmentAttributes(){ return new net.minecraft.world.attribute.EnvironmentAttributeSystem(){
  public <V> V getValue(net.minecraft.world.attribute.EnvironmentAttribute<V> a, net.minecraft.world.phys.Vec3 v){ return (V)(Boolean)derrete.test((int)Math.floor(v.x),(int)Math.floor(v.z)); } }; }
 public int getHeight(net.minecraft.world.level.levelgen.Heightmap.Types t,int x,int z){ int y=getMaxY(); while(y>=getMinY()&&livre(getBlockState(new BlockPos(x,y,z)))) y--; return y+1; }
 // como no jogo: camada de neve não segura o mapa de alturas
 static boolean livre(BlockState s){ return s.isAir()||s.toString().equals("Block{minecraft:snow}"); }
 public BlockState getBlockState(BlockPos p){ BlockState s=b.get(k(p.x,p.y,p.z)); return s!=null?s:p.y<64?PEDRA:AR; } }
