package net.minecraft.commands;
public class Commands { public enum CommandSelection { ALL } public java.util.List<String> feitos=new java.util.ArrayList<>();
 public static <T> java.util.function.Predicate<T> hasPermission(net.minecraft.server.permissions.PermissionCheck p){ return x->true; }
 public void performPrefixedCommand(CommandSourceStack s,String c){ feitos.add(c); } }
