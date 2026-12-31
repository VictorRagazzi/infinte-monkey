package net.minecraft.commands;
public class CommandSourceStack { public net.minecraft.server.MinecraftServer s; public java.util.List<String> ditos=new java.util.ArrayList<>();
 public CommandSourceStack(net.minecraft.server.MinecraftServer s){this.s=s;}
 public net.minecraft.server.MinecraftServer getServer(){return s;} public net.minecraft.server.level.ServerLevel getLevel(){return s.overworld();}
 public net.minecraft.world.phys.Vec3 getPosition(){return new net.minecraft.world.phys.Vec3(0.5,70,0.5);}
 public void sendSystemMessage(net.minecraft.network.chat.Component c){ ditos.add(c.toString()); System.out.println("  chat> "+c.toString().replaceAll("\u00a7.","")); } }
