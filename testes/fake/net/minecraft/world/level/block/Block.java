package net.minecraft.world.level.block;
public class Block { String n; public Block(String n){this.n=n;} public net.minecraft.world.level.block.state.BlockState defaultBlockState(){ return new net.minecraft.world.level.block.state.BlockState("Block{minecraft:"+n+"}"); } }
