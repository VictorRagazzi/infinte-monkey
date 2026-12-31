package net.minecraft.world.entity.monster;
public class Enderman extends net.minecraft.world.entity.Mob { public net.minecraft.world.level.block.state.BlockState b; public Enderman(){super("enderman",5,64,5);} public net.minecraft.world.level.block.state.BlockState getCarriedBlock(){return b;} public void setCarriedBlock(net.minecraft.world.level.block.state.BlockState s){b=s;} }
