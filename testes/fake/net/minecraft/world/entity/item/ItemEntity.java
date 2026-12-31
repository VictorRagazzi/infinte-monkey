package net.minecraft.world.entity.item;
public class ItemEntity extends net.minecraft.world.entity.Entity { net.minecraft.world.item.ItemStack s; public ItemEntity(net.minecraft.world.item.Item i,double x,double y,double z){super("item",x,y,z); s=new net.minecraft.world.item.ItemStack(i);} public net.minecraft.world.item.ItemStack getItem(){return s;} }
