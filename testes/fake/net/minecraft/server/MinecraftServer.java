package net.minecraft.server;
import net.minecraft.server.level.ServerLevel;
public class MinecraftServer { ServerLevel o=new ServerLevel(), f=new ServerLevel(); { o.d=net.minecraft.world.level.Level.OVERWORLD; f.d=net.minecraft.world.level.Level.END; }
 net.minecraft.commands.Commands c=new net.minecraft.commands.Commands(); public java.util.concurrent.ConcurrentLinkedQueue<Runnable> q=new java.util.concurrent.ConcurrentLinkedQueue<>();
 public ServerTickRateManager r=new ServerTickRateManager(); public ServerTickRateManager tickRateManager(){return r;}
 public ServerLevel overworld(){return o;} public Iterable<ServerLevel> getAllLevels(){return java.util.List.of(o,f);} public ServerLevel fim(){return f;}
 public net.minecraft.commands.Commands getCommands(){return c;} public void execute(Runnable r){q.add(r);} public net.minecraft.commands.CommandSourceStack createCommandSourceStack(){return new net.minecraft.commands.CommandSourceStack(this);} }
