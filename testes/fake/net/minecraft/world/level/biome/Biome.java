package net.minecraft.world.level.biome;
public class Biome { public enum Precipitation { NONE, RAIN, SNOW } Precipitation p; public Biome(Precipitation p){this.p=p;}
 public Precipitation getPrecipitationAt(net.minecraft.core.BlockPos pos,int nivelDoMar){ return p; } }
